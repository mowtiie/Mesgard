<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.webp" alt="Mesgard icon" width="160" height="160">

# Mesgard

**Your team. Your chat. Your server.**

Mesgard is a free, open-source messaging app for any organization: a company, a school, a clinic, a club or an agency. People chat in an Android app, and every message is stored on a server that **you** own and control, whether that's a Supabase Cloud project or a self-hosted instance.

![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)

</div>

## Features

* **Your data stays with you:** everything lives in your own [Supabase](https://supabase.com) project, cloud or self-hosted. Each organization sees only its own data, enforced by Row Level Security.
* **Chat:** direct messages and group chats, with typing indicators and online status.
* **Announcements:** groups where only moderators post, for a whole school, a department or a section.
* **Photos, files and voice messages:** share pictures and documents, or record a voice message.
* **Easy administration:** add people one by one or from a CSV file, manage groups, reset passwords and read the audit log.
* **Two-step verification:** optional sign in codes from any authenticator app, and the server enforces it.
* **Works offline:** messages are saved on the phone (encrypted) and send when the connection returns.
* **No Google:** notifications use [UnifiedPush](https://unifiedpush.org), with no Firebase and no Google services, and can run on your own push server.
* **Privacy options:** app lock, screen privacy, and a choice of how much a notification shows.

**Not end-to-end encrypted.** Messages are protected in transit and on the phone, but your server can read them. This is on purpose, so your institution can search, audit and keep its own records.

## Getting started

You need a phone with Android 8.0 or later, a Supabase project reachable over HTTPS, and a computer with Node.js 18+, Git and the Supabase CLI.

1. Create a Supabase project at [supabase.com](https://supabase.com).
2. Clone this repository, run `supabase login`, then run the setup and answer its questions:
   ```
   node scripts/server/index.mjs setup --project-ref <project ref>
   ```
3. Install Mesgard, open the link the setup printed, and sign in with the administrator's email and the temporary password.

**Only use the public key.** Never paste a secret or `service_role` key into the app: it bypasses Row Level Security.

See [docs/SETUP.md](docs/SETUP.md) for the full steps, adding people, two-step verification, push notifications, updating and troubleshooting.

## Download

Get the latest `.apk` from [Releases](https://github.com/mowtiie/Mesgard/releases).

To check that a download is genuine, see [docs/VERIFY.md](docs/VERIFY.md). To build and test Mesgard yourself, see [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

## Security

To report a vulnerability, see [SECURITY.md](SECURITY.md).

## License

This project is licensed under the GNU Affero General Public License v3.0 or later. See the [LICENSE](LICENSE) file for details.

## Credits

Illustrations are from [unDraw](https://undraw.co/) by Katerina Limpitsouni.
