-- Voice messages: a recording is the only attachment of a message, stored as audio/mp4 with its duration and waveform.
-- An organization can turn them off. The server limits the file size because it cannot read the duration. api_level is 28.

update storage.buckets
set allowed_mime_types = allowed_mime_types || array['audio/mp4']
where id = 'message-attachments' and not ('audio/mp4' = any (allowed_mime_types));

alter table public.attachments add column duration_ms integer;
alter table public.attachments add column waveform smallint[];

alter table public.attachments add constraint attachments_voice_message_fields check (
  (mime_type = 'audio/mp4' and duration_ms between 1 and 300000
    and (waveform is null or (cardinality(waveform) between 1 and 128 and 0 <= all (waveform) and 100 >= all (waveform))))
  or (mime_type <> 'audio/mp4' and duration_ms is null and waveform is null)
);

alter table public.organizations add column voice_messages_enabled boolean not null default true;

create function public.get_voice_message_rules(target_org_id uuid)
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $$
begin
  perform private.require_mfa();
  if not private.is_org_member(target_org_id) then
    raise exception 'Only members of the organization can ask' using errcode = '42501';
  end if;
  return (
    select jsonb_build_object('enabled', voice_messages_enabled)
    from public.organizations where id = target_org_id
  );
end;
$$;

create function public.set_voice_message_policy(target_org_id uuid, enabled boolean)
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
  perform private.require_mfa();
  if not private.has_org_role(target_org_id, array['org_admin']) then
    raise exception 'Only an organization admin can change whether voice messages are allowed' using errcode = '42501';
  end if;
  update public.organizations set voice_messages_enabled = enabled where id = target_org_id;
  perform private.record_audit_event(
    target_org_id, 'organization.voice_messages_policy_changed', 'organization', target_org_id,
    jsonb_build_object('enabled', enabled)
  );
end;
$$;

drop function public.send_message(uuid, uuid, text, jsonb, uuid, uuid[]);

create function public.send_message(
  new_message_id uuid,
  target_conversation_id uuid,
  new_body text,
  new_attachments jsonb default '[]'::jsonb,
  new_reply_to uuid default null,
  new_mentions uuid[] default '{}'
)
returns timestamptz
language plpgsql
security definer
set search_path = ''
as $$
declare
  sender uuid := (select auth.uid());
  conversation_org uuid;
  attachment jsonb;
  object_path text;
  object_row storage.objects;
  image_width integer;
  image_height integer;
  voice_duration integer;
  voice_waveform smallint[];
  sent_at timestamptz;
begin
  perform private.require_mfa();
  if sender is null or not private.can_post_to_conversation(target_conversation_id) then
    raise exception 'Not allowed to post to this conversation' using errcode = '42501';
  end if;
  if jsonb_typeof(new_attachments) is distinct from 'array' or jsonb_array_length(new_attachments) > 10 then
    raise exception 'A message can carry at most 10 attachments' using errcode = '22023';
  end if;

  select org_id into conversation_org from public.conversations where id = target_conversation_id;

  insert into public.messages (
    id, org_id, conversation_id, sender_id, body, has_attachments, reply_to_message_id, mentioned_user_ids
  )
  values (
    new_message_id, conversation_org, target_conversation_id, sender, new_body,
    jsonb_array_length(new_attachments) > 0, new_reply_to, coalesce(new_mentions, '{}')
  )
  on conflict (id) do nothing;

  select created_at into sent_at from public.messages
  where id = new_message_id and sender_id = sender and conversation_id = target_conversation_id;
  if sent_at is null then
    raise exception 'Message id already used' using errcode = '23505';
  end if;

  for attachment in select * from jsonb_array_elements(new_attachments) loop
    object_path := attachment ->> 'storage_path';
    if object_path is null or object_path not like target_conversation_id::text || '/' || new_message_id::text || '/%' then
      raise exception 'Attachment path does not belong to this message' using errcode = '22023';
    end if;

    select * into object_row from storage.objects
    where bucket_id = 'message-attachments' and name = object_path and owner_id = sender::text;
    if not found then
      raise exception 'Attachment has not been uploaded' using errcode = '22023';
    end if;

    -- The size is only a layout hint from the client, so it is kept for images and ignored when out of range.
    image_width := null;
    image_height := null;
    if (object_row.metadata ->> 'mimetype') like 'image/%'
      and (attachment ->> 'width') ~ '^[0-9]{1,5}$' and (attachment ->> 'height') ~ '^[0-9]{1,5}$'
      and (attachment ->> 'width')::integer between 1 and 20000
      and (attachment ->> 'height')::integer between 1 and 20000
    then
      image_width := (attachment ->> 'width')::integer;
      image_height := (attachment ->> 'height')::integer;
    end if;

    -- The duration and waveform are display hints. The limit that is enforced is the file size, because the server
    -- cannot read the duration from the recording.
    voice_duration := null;
    voice_waveform := null;
    if (object_row.metadata ->> 'mimetype') = 'audio/mp4' then
      if not (select voice_messages_enabled from public.organizations where id = conversation_org) then
        raise exception 'Voice messages are turned off in this organization' using errcode = '42501';
      end if;
      if jsonb_array_length(new_attachments) <> 1 or btrim(coalesce(new_body, '')) <> '' then
        raise exception 'A voice message has one recording and no text' using errcode = '22023';
      end if;
      if (object_row.metadata ->> 'size')::bigint > 2097152 then
        raise exception 'A voice message can be at most 2 MiB' using errcode = '22023';
      end if;
      if coalesce(attachment ->> 'duration_ms', '') !~ '^[0-9]{1,7}$' or (attachment ->> 'duration_ms')::integer not between 1 and 300000 then
        raise exception 'A voice message lasts between 1 millisecond and 5 minutes' using errcode = '22023';
      end if;
      voice_duration := (attachment ->> 'duration_ms')::integer;
      if jsonb_typeof(attachment -> 'waveform') = 'array'
        and jsonb_array_length(attachment -> 'waveform') between 1 and 128
        and not exists (
          select 1 from jsonb_array_elements(attachment -> 'waveform') as sample
          where not (case when jsonb_typeof(sample) = 'number' then (sample #>> '{}')::numeric between 0 and 100 else false end)
        )
      then
        select array_agg(round((sample #>> '{}')::numeric)::smallint order by position)
        into voice_waveform
        from jsonb_array_elements(attachment -> 'waveform') with ordinality as samples (sample, position);
      end if;
    end if;

    insert into public.attachments (
      id, org_id, message_id, storage_path, mime_type, size_bytes, file_name, width, height, duration_ms, waveform
    )
    values (
      coalesce((attachment ->> 'id')::uuid, gen_random_uuid()), conversation_org, new_message_id, object_path,
      object_row.metadata ->> 'mimetype', (object_row.metadata ->> 'size')::bigint,
      coalesce(attachment ->> 'file_name', 'attachment'), image_width, image_height, voice_duration, voice_waveform
    )
    on conflict (storage_path) do nothing;
  end loop;

  return sent_at;
end;
$$;

drop function public.list_push_deliveries(uuid);

create function public.list_push_deliveries(target_message_id uuid)
returns table (
  endpoint text,
  p256dh text,
  auth_secret text,
  recipient_id uuid,
  preview text,
  conversation_id uuid,
  conversation_type text,
  conversation_title text,
  sender_name text,
  body text,
  message_kind text
)
language sql
stable
security definer
set search_path = ''
as $$
  select
    subscription.endpoint,
    subscription.p256dh,
    subscription.auth_secret,
    participant.user_id as recipient_id,
    mode.preview,
    conversation.id as conversation_id,
    conversation.type as conversation_type,
    case when conversation.type = 'direct' then null else conversation.title end as conversation_title,
    case when mode.preview = 'hidden' then null else sender.display_name end as sender_name,
    case when mode.preview = 'sender_and_text' then message.body end as body,
    case
      when mode.preview = 'hidden' then 'text'
      when exists (
        select 1 from public.attachments as recording
        where recording.message_id = message.id and recording.mime_type = 'audio/mp4'
      ) then 'voice'
      else 'text'
    end as message_kind
  from public.messages as message
  join public.conversations as conversation on conversation.id = message.conversation_id
  join public.organizations as organization on organization.id = conversation.org_id
  join public.profiles as sender on sender.id = message.sender_id
  join public.conversation_participants as participant
    on participant.conversation_id = conversation.id
   and participant.user_id <> message.sender_id
   and (not participant.muted or participant.user_id = any (message.mentioned_user_ids))
  join public.push_subscriptions as subscription on subscription.user_id = participant.user_id
  left join public.user_settings as settings on settings.user_id = participant.user_id
  cross join lateral (
    select coalesce(settings.notification_preview, organization.notification_preview_default) as preview
  ) as mode
  where message.id = target_message_id
    and message.deleted_at is null;
$$;

create or replace function public.export_person_messages(
  target_org_id uuid,
  target_user_id uuid,
  page_size integer default 200,
  before_created_at timestamptz default null,
  before_message_id uuid default null
)
returns table (
  message_id uuid,
  conversation_type text,
  conversation_title text,
  created_at timestamptz,
  edited_at timestamptz,
  deleted_at timestamptz,
  body text,
  deleted_original text,
  earlier_versions jsonb,
  attachments jsonb
)
language plpgsql
stable
security definer
set search_path = ''
as $$
begin
  perform private.require_mfa();
  if not private.has_org_role(target_org_id, array['org_admin']) then
    raise exception 'Only an organization admin can export data' using errcode = '42501';
  end if;
  if not private.person_is_known_in_org(target_org_id, target_user_id) then
    raise exception 'Person not found in this organization' using errcode = 'P0002';
  end if;
  return query
  select
    message.id,
    conversation.type,
    conversation.title,
    message.created_at,
    message.edited_at,
    message.deleted_at,
    message.body,
    archived.body,
    coalesce((
      select jsonb_agg(jsonb_build_object('text', edit.body, 'edited_at', edit.edited_at) order by edit.edited_at)
      from public.message_edits as edit where edit.message_id = message.id
    ), '[]'::jsonb),
    coalesce((
      select jsonb_agg(
        jsonb_build_object(
          'file_name', attachment.file_name, 'mime_type', attachment.mime_type, 'size_bytes', attachment.size_bytes
        ) || case
          when attachment.duration_ms is null then '{}'::jsonb
          else jsonb_build_object('duration_ms', attachment.duration_ms)
        end
        order by attachment.file_name
      )
      from public.attachments as attachment where attachment.message_id = message.id
    ), '[]'::jsonb)
  from public.messages as message
  join public.conversations as conversation on conversation.id = message.conversation_id
  left join public.deleted_message_bodies as archived on archived.message_id = message.id
  where message.org_id = target_org_id
    and message.sender_id = target_user_id
    and not private.message_in_user_created_group(message.id)
    and (before_created_at is null or (message.created_at, message.id) < (before_created_at, before_message_id))
  order by message.created_at desc, message.id desc
  limit least(greatest(page_size, 1), 500);
end;
$$;

revoke execute on function
  public.get_voice_message_rules(uuid),
  public.set_voice_message_policy(uuid, boolean),
  public.send_message(uuid, uuid, text, jsonb, uuid, uuid[])
from public, anon;
grant execute on function
  public.get_voice_message_rules(uuid),
  public.set_voice_message_policy(uuid, boolean),
  public.send_message(uuid, uuid, text, jsonb, uuid, uuid[])
to authenticated;

revoke execute on function public.list_push_deliveries(uuid) from public, anon, authenticated;
grant execute on function public.list_push_deliveries(uuid) to service_role;

create or replace function public.server_info()
returns jsonb
language sql
immutable
set search_path = ''
as $$
  select jsonb_build_object('api_level', 28);
$$;
