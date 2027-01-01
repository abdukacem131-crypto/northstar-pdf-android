# Privacy, permissions and data safety

## Summary

Northstar PDF works on-device. It does not include analytics, ads, crash reporters or third-party
tracking SDKs. Documents, annotations, settings and timer data stay in app-private storage unless
the user explicitly exports or shares a file. There is no network code in the app today.

## Data stored

| Data | Location | Notes |
| --- | --- | --- |
| Imported PDFs | App-private files | Copied from the URI selected through Android's document picker. Originals are untouched. |
| Images/GIFs inserted into pages | App-private files | Attached to the document; removed when the document is permanently deleted. |
| Annotations | Room database | Stored per page as JSON; never includes PDF passwords. |
| Reading state, tabs, bookmarks, folders | Room database | Needed for resume and tab restore. |
| Settings | DataStore | Theme, gesture, writing, export defaults, timer duration. |
| Timer state | Memory only | Ends when Android closes the process. |
| Exported PDFs | User-chosen location or app cache | Shared exports are cached and shared through `FileProvider`; temp exports are deleted after saving/cancel/failure. |

PDF passwords are never written to Room, DataStore, files, backups or logs. A password lives only
in memory for the current reader session; after a restart or when the session ends it must be
entered again.

## Permissions

The manifest requests **no runtime permissions** at this stage. File access uses the Storage Access
Framework (document picker/create document) and share intents, which do not need storage
permissions. Audio recording is not implemented, so neither `RECORD_AUDIO` nor
`POST_NOTIFICATIONS` is requested. If audio or timer notifications are added later, request the
permission only when the feature is first used and update this document and the Play Console data
safety form.

## Network and sharing

- Nothing is uploaded automatically. Export/share only happens when the user taps Export or Share.
- OCR/AI services are not implemented. Any future service must require explicit consent, state
  whether processing is on-device or remote, and never upload document content silently.
- The donation page opens WhatsApp only when the user taps the contact button. No payment data is
  handled in the app.

## User controls and deletion

- Trash, restore, permanent delete and "empty trash" are available in the library. Permanently
  deleted documents remove their PDF, media and Room rows.
- Clearing app storage in Android settings removes all app data.
- Backup/restore is not implemented yet; Android Auto Backup behaviour should be reviewed before
  release (database and annotation files may be backed up by the OS unless disabled).

## Play Console data safety draft

- Data collected: none by the developer.
- Data shared: none by the developer.
- Data processed on device only: documents, annotations, media, settings.
- Security practices: data is not transmitted; no account is required.
- Update this section before every release to match the shipped code.
