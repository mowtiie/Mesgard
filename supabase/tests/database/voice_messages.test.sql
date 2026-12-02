begin;
select plan(16);

-- Seed: organization a has the administrator a01, staff a02 and students a04 and a06 (a06 is not in conversation 1).
-- Organization b has the student b04. Voice messages are on by default.

create function pg_temp.upload_recording(message_number integer, recording_size integer default 20480)
returns void
language plpgsql
as $$
begin
  insert into storage.objects (bucket_id, name, owner_id, metadata)
  values (
    'message-attachments',
    tests.seed_id('40', 'a', 1) || '/' || tests.seed_id('50', 'a', message_number) || '/voice',
    tests.seed_id('20', 'a', 4),
    jsonb_build_object('size', recording_size, 'mimetype', 'audio/mp4')
  );
end;
$$;

create function pg_temp.send_recording(
  message_number integer,
  recording jsonb,
  message_text text default ''
)
returns timestamptz
language sql
as $$
  select public.send_message(
    tests.seed_id('50', 'a', message_number),
    tests.seed_id('40', 'a', 1),
    message_text,
    jsonb_build_array(
      jsonb_build_object(
        'storage_path', tests.seed_id('40', 'a', 1) || '/' || tests.seed_id('50', 'a', message_number) || '/voice',
        'file_name', 'voice.m4a'
      ) || recording
    )
  );
$$;

select tests.authenticate_as(tests.seed_id('20', 'a', 4));
select pg_temp.upload_recording(80);
select lives_ok(
  $$select pg_temp.send_recording(80, '{"duration_ms": 42000, "waveform": [0, 50.4, 100]}')$$,
  'a participant can send a voice message'
);
select results_eq(
  format(
    $$select mime_type, duration_ms, waveform from public.attachments where message_id = %L$$,
    tests.seed_id('50', 'a', 80)
  ),
  $$values ('audio/mp4'::text, 42000, array[0, 50, 100]::smallint[])$$,
  'the recording keeps its duration and the waveform rounded to whole values'
);

select pg_temp.upload_recording(81);
select lives_ok(
  $$select pg_temp.send_recording(81, '{"duration_ms": 1000, "waveform": [0, 150]}')$$,
  'a waveform with a value out of range does not stop the message'
);
select is(
  (select waveform from public.attachments where message_id = tests.seed_id('50', 'a', 81)),
  null,
  'an out of range waveform is stored as null'
);

select pg_temp.upload_recording(82);
select throws_ok(
  $$select pg_temp.send_recording(82, '{}')$$,
  '22023',
  null,
  'a recording without a duration is refused'
);

select pg_temp.upload_recording(83);
select throws_ok(
  $$select pg_temp.send_recording(83, '{"duration_ms": 300001}')$$,
  '22023',
  null,
  'a recording longer than 5 minutes is refused'
);

select pg_temp.upload_recording(84, 2097153);
select throws_ok(
  $$select pg_temp.send_recording(84, '{"duration_ms": 60000}')$$,
  '22023',
  null,
  'a recording larger than 2 MiB is refused'
);

select pg_temp.upload_recording(85);
select throws_ok(
  $$select pg_temp.send_recording(85, '{"duration_ms": 60000}', 'Listen to this')$$,
  '22023',
  null,
  'a voice message cannot carry text'
);

select pg_temp.upload_recording(86);
insert into storage.objects (bucket_id, name, owner_id, metadata)
values (
  'message-attachments',
  tests.seed_id('40', 'a', 1) || '/' || tests.seed_id('50', 'a', 86) || '/photo',
  tests.seed_id('20', 'a', 4),
  '{"size": 2048, "mimetype": "image/png"}'
);
select throws_ok(
  format(
    $$select public.send_message(%L, %L, '', jsonb_build_array(
      jsonb_build_object('storage_path', '%s/%s/voice', 'file_name', 'voice.m4a', 'duration_ms', 60000),
      jsonb_build_object('storage_path', '%s/%s/photo', 'file_name', 'photo.png')))$$,
    tests.seed_id('50', 'a', 86), tests.seed_id('40', 'a', 1),
    tests.seed_id('40', 'a', 1), tests.seed_id('50', 'a', 86),
    tests.seed_id('40', 'a', 1), tests.seed_id('50', 'a', 86)
  ),
  '22023',
  null,
  'a voice message cannot be sent together with another attachment'
);

select tests.authenticate_as(tests.seed_id('20', 'a', 2));
select throws_ok(
  format($$select public.set_voice_message_policy(%L, false)$$, tests.seed_id('10', 'a', 0)),
  '42501',
  null,
  'staff cannot change whether voice messages are allowed'
);

select tests.authenticate_as(tests.seed_id('20', 'a', 1));
select lives_ok(
  format($$select public.set_voice_message_policy(%L, false)$$, tests.seed_id('10', 'a', 0)),
  'an administrator turns voice messages off'
);
select is(
  (select count(*)::int from public.audit_logs where action = 'organization.voice_messages_policy_changed'),
  1,
  'turning voice messages off is audited'
);

select tests.authenticate_as(tests.seed_id('20', 'a', 4));
select is(
  public.get_voice_message_rules(tests.seed_id('10', 'a', 0)) ->> 'enabled',
  'false',
  'a member can read that voice messages are off'
);
select pg_temp.upload_recording(87);
select throws_ok(
  $$select pg_temp.send_recording(87, '{"duration_ms": 60000}')$$,
  '42501',
  null,
  'a voice message is refused while the organization has turned them off'
);

select tests.authenticate_as(tests.seed_id('20', 'b', 4));
select throws_ok(
  format($$select public.get_voice_message_rules(%L)$$, tests.seed_id('10', 'a', 0)),
  '42501',
  null,
  'a member of another organization cannot read the rules'
);

select tests.authenticate_as(tests.seed_id('20', 'a', 6));
select is(
  (select count(*)::int from public.attachments where mime_type = 'audio/mp4'),
  0,
  'a non-participant cannot read voice message records'
);

select * from finish();
rollback;
