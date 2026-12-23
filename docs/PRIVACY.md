# Privacy

Salvia works offline.

- Images are read from the file you pick and copied to the app's private
  cache folder while the job runs. The copy is deleted when the job ends or
  when the app starts again.
- Upscaling runs on the device with MNN. No image, file name or result leaves
  the phone.
- The app has no network permission, no analytics, no crash reporter and no
  advertising or tracking library.
- The only data stored are your preferences (theme, model, output format) and
  the last version code, kept in a private DataStore file.
- Results are written to `Pictures/Salvia` in the shared gallery.
- Android backup is enabled for the preferences file only; it contains no
  images.

Permissions used:

| Permission | Why |
| --- | --- |
| `POST_NOTIFICATIONS` (Android 13+) | Show progress and result notifications |
| `WRITE_EXTERNAL_STORAGE` (Android 9 and older) | Save results to `Pictures/Salvia` |
