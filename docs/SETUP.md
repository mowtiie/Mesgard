# Setting up your Mesgard server

Mesgard stores every message in your own [Supabase](https://supabase.com) project, cloud or self-hosted. Setting one up takes a few minutes with the setup tool in this repository.

## Requirements

* **Phones:** Android 8.0 or later.
* **Server:** a Supabase project reachable over HTTPS.
* **To set it up:** a computer with [Node.js](https://nodejs.org) 18+, [Git](https://git-scm.com) and the [Supabase CLI](https://supabase.com/docs/guides/local-development/cli/getting-started). Or nothing at all, using [GitHub](#from-github-without-installing-anything).
* **Optional:** an authenticator app (two-step verification) and a push app such as [ntfy](https://ntfy.sh) (notifications).

## Steps

1. **Create a Supabase project** at [supabase.com](https://supabase.com). Choose a region near your users and save the database password.
   * Enable Data API: **on**.
   * Automatically expose new tables: **off**.
   * Enable automatic RLS: **on**.
   * Copy the **project ref** (the 20 letters in the project address).
2. **Get the tools:**
   ```
   git clone https://github.com/mowtiie/Mesgard.git
   cd Mesgard
   supabase login
   ```
3. **Run the setup** and answer the questions (organization name, administrator email and name, and whether to require two-step verification, where Enter means yes):
   ```
   node scripts/server/index.mjs setup --project-ref <project ref>
   ```
   It prints a **link**, the **public key** and a one-time **temporary password**. Keep them. Every line of the final checklist should say `[ok]`. If not, the line tells you what to do, and you can run the command again.
4. **Connect the phone:** install Mesgard, open the link on the phone, and sign in with the administrator's email and the temporary password. The app then guides you through two-step verification (if chosen) and a new password.

**Only use the public key.** Never paste a secret or `service_role` key into the app: it bypasses Row Level Security. The app accepts only the public key.

## Building the app with your server built in

To let phones connect without typing anything, build the app yourself: put `supabase.url` and `supabase.anonKey` (the public key) in `local.properties`, or set `SUPABASE_URL` and `SUPABASE_ANON_KEY`, then build. The app opens straight to the Sign in screen. If the server cannot be used (wrong key, not a Supabase server, or no answer while the phone is online), it opens the setup screen instead and says what went wrong.

## From GitHub, without installing anything

Not run on GitHub yet, so treat it as untested.

1. Copy (fork) this repository to your GitHub account.
2. In your copy, add the secrets `SUPABASE_ACCESS_TOKEN`, `SUPABASE_DB_PASSWORD` and `MESGARD_ADMIN_PASSWORD` (12+ characters) under **Settings → Secrets and variables → Actions**.
3. Open **Actions → Deploy backend → Run workflow**, and enter the project ref and the organization details.

## After setup

* **Connect more phones:** share the setup link, a QR code of it, or the server address and public key. The app only accepts `https` addresses.
* **Add people:** **Settings → Administration → Members**. Add one by one or import a CSV file (an email column is required, and an optional role column can say `member`, `staff` or `admin`; no role means member). Each person gets a temporary password, shown once, and chooses their own at first sign in.
* **Groups and audit log:** also under **Administration**.
* **Change server:** tap **Change server** on the Sign in screen (not while signed in).

## Two-step verification

People enter a 6-digit code from an authenticator app when they sign in. The server enforces it, not just the app.

* **Who:** administrators and staff when it is required. Members can turn it on themselves in **Settings → Account**.
* **New server:** the setup asks, and yes is the default.
* **Existing server:** set up your own first in **Settings → Account**, then run this in the Supabase SQL Editor:
  ```sql
  update private.mfa_settings set enforced = true;
  ```
* **Lost phone:** an administrator resets it in **Members → Reset two-step verification**. There are no backup codes and no SMS.

### If the only administrator is locked out

Run this in the SQL Editor to remove their factor:

```sql
delete from auth.mfa_factors
where user_id = (select id from auth.users where email = 'admin@example.org');
```

To turn the requirement off for everyone for a while:

```sql
update private.mfa_settings set enforced = false;
```

## Push notifications

Optional. Without it, messages arrive only while the app is open.

1. Run `node scripts/server/index.mjs push --project-ref <project ref>`. Add `--push-hosts ntfy.example.org` to allow only your own push server.
2. On each phone, install a push app such as ntfy and choose it in **Settings → Notifications**.

An institution can run its own push server, so notifications also work on an internal network with no internet. Each person chooses what a notification shows: sender and text, sender only (default), or nothing.

## Removing and erasing people

* **Remove:** the person leaves the organization. Their messages stay, and you can add them back later.
* **Remove and erase:** also deletes their personal data (name, email, devices, sign in details). It **cannot be undone**, and the person cannot return.
* Find both in **Settings → Administration → Members → Remove**. Erase is a checkbox that appears only when the server allows it, and not for someone who is in another organization.

Choose what erasing means for your server in the SQL Editor (`keep_messages` is the default):

```sql
update private.erasure_settings set mode = 'keep_messages';
```

| Mode | Result |
|---|---|
| `keep_messages` | Personal data is erased. Messages stay and show "Former member". |
| `blank_messages` | The same, and the person's messages and files are erased too. |
| `off` | Nobody can be erased. |

Backups and Supabase's own logs are not erased. Ask your data protection officer which mode fits before the first erasure. If an erase fails half way, the person is already removed. Open **Administration → Former members** and choose **Erase** again: it is safe to repeat.

## Updating

Update the server first, then the app.

1. Back up the database.
2. Run `git pull`, then the same setup command again. It only applies what is new and creates nothing twice. A server from before the role rename keeps working: the update changes the old `student` role to `member` for everyone.
3. Install the new app.

Check a server at any time with `node scripts/server/index.mjs doctor`. It only reads, and tells you what to fix. If the server is older than the app, the app shows "This server needs an update".

## Setting up the backend by hand

```
supabase link --project-ref <your-project-ref>
supabase db push
supabase functions deploy admin-users
```

In the dashboard under **Authentication**, keep Email on, turn public sign-ups off and enable TOTP. Create the administrator under **Authentication → Users → Add user** (keep Auto Confirm on), then run this in the SQL Editor with your own name, short name and email:

```sql
with new_organization as (
  insert into public.organizations (name, slug)
  values ('Example Organization', 'example')
  returning id
)
insert into public.org_members (org_id, user_id, role)
select new_organization.id, users.id, 'org_admin'
from new_organization, auth.users as users
where users.email = 'admin@example.org';
```

## Troubleshooting

**"Supabase CLI was not found"**: install it and open a new terminal.

**"No project selected"**: add `--project-ref <ref>` to the command.

**A setup step failed**: fix the cause shown above it and run the command again.

**Forgot the temporary password**: set a new one in the Supabase dashboard, under **Authentication → Users**.

**Locked out by two-step verification**: see [If the only administrator is locked out](#if-the-only-administrator-is-locked-out).

**Push does nothing**: run `doctor`, then check that each phone has a push app chosen.

**"Unable to reach the server"**: check the phone's connection and the server address.
