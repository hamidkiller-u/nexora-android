# Android signing and updates

The original APK has package `ir.nexora.android`, versionCode 101, versionName 1.0.1.

Original signing certificate SHA-256:

`6f54694f1662835fe70bf8a55df46f6330da8f8911c78120f198c8804e2b2279`

The APK contains a public certificate, **not the signing private key**. Decompiling it does not recover that key. This project uses the same package and versionCode 202 (versionName 2.1.0), but a newly generated release key. Android will reject an in-place update from the old signer (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`).

Export configurations using the old app before uninstalling it. Alternatively, recover the original private keystore and password from a genuine backup, or investigate Play App Signing if the original application was distributed that way. No signature bypass is used.

The newly generated PKCS12 keystore, alias and passwords are delivered separately in `Nexora-signing-private`. Keep at least two private offline backups. Do not upload them to the source repository or attach them to a GitHub release. All future releases in the new signing line must use this same key.

New release certificate SHA-256: `72c98023fb62b4a7e94588d0964f4188cfe4156d2485b0fe7f697babf79d37b8`.

The debug APK uses the SDK debug signing certificate and is **not** the release distribution artifact. Use the signed preview APK for the new release line.
