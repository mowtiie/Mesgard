# Verifying a release

Only install Mesgard releases that pass these checks. They confirm the file is a genuine, unmodified build.

## APK signature

Check the APK with [apksigner](https://developer.android.com/studio/command-line/apksigner.html#options-verify):

```
apksigner verify --print-certs --verbose mesgard-vX.X.apk
```

The output must start with `Verifies`, and the certificate's SHA-256 digest must match:

```
8B:67:51:F3:C3:31:85:63:5F:98:95:30:B6:C0:73:A1:39:7B:3D:41:2B:EF:AE:69:06:A2:EB:58:45:D2:DE:63
```

## PGP signature

Each release also comes with a detached `.asc` signature. It confirms that I published the file, independent of GitHub.

Import my public key and check that GPG shows this fingerprint:

```
curl -O https://mowtiie.cc/PGP_PUBLIC_KEY.asc
gpg --import PGP_PUBLIC_KEY.asc
```

```
9EA2 8F46 7802 5092 7643 1B69 42B5 FA42 AA63 90E1
```

A matching fingerprint, not the import, is what establishes trust. Then verify the download:

```
gpg --verify mesgard-vX.X.apk.asc mesgard-vX.X.apk
```

Use both checks for the highest confidence.

## Crash reports

Each release also has a `mapping-<version>.txt` file, used to read crash reports with `retrace` from the Android SDK.
