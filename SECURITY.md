# Security and privacy in the engineering preview

Use a separate test environment and sample data. AURA does not require root. The project excludes Play Integrity spoofing. No Play Integrity verdict, banking-app compatibility or production ROM security claim has been established.

## What the app can access

| Feature | Access and retention | User control |
|---|---|---|
| Local reads | Time and battery level through the app's private reader | Ask while unlocked |
| Private notes | Labels and values encrypted with AES-GCM and Android Keystore in the app's no-backup directory | Review text-command changes, edit or delete in Memory |
| Dictation | Microphone and Android's available on-device recognizer | Tap Speak, stop or type instead |
| Wake phrase | Microphone foreground service and notification access. A separate encrypted file holds three acoustic templates and speaker vectors. Raw wake audio stays in working memory. | Enroll using device credentials, start a timed session, stop it or delete the voice profile |
| Camera | Camera permission. Saved JPEGs go to shared Pictures/AURA via MediaStore. | Tap Shutter. Manage saved pictures separately in the gallery. |
| Share prompt | Reviewed draft sent to Android's chooser | Select a trusted recipient or cancel |
| Ask online | Network permission. The chosen relay receives the draft, provider choice and relay authorization. It uses its own provider API key. | Review the text and endpoint, then tap Send once or close the dialog |

Denying a microphone or camera permission leaves typed local reads available. Clearing a notebook does not erase a voice profile, gallery photos or any data already shared with another service. Never use test notes for passwords, recovery codes or secrets.

## Limits of speaker matching

A similar voice or a recording can pass the wake filter. A fresh spoken code checks a transcript. Neither authenticates a person. The app never uses voice to dismiss Android's keyguard. Recent acoustic patterns are checked for duplicate matches within a ten-minute window. The private trial counters clear on pause. See [testing limits](docs/MODELS.md).

## Network and credentials

The app blocks cleartext traffic. Use only a trusted private HTTPS relay. Keep provider keys outside the APK and repo. Online replies are display-only. AURA does not append saved notes or previous replies to the prompt. Text you type or dictate into the draft can itself contain private information. Closing the dialog cannot recall a sent request. Provider billing and data policies may apply.

## Reporting a problem

Report sensitive findings privately to the repository owner through an agreed private channel. Include the version, device family, Android API level, reproduction steps with dummy data and observed impact. Remove tokens, serial numbers, voice recordings, note contents and signing material from all reports. Avoid public issues for vulnerabilities. No dedicated security mailbox is currently listed.
