# Third-party notices

KDrive bundles or links against the following third-party components.

## CloudStream 3

- Project: https://github.com/recloudstream/cloudstream
- License: GNU General Public License v3.0
- Usage: `app/libs/cloudstream3.jar` is an unmodified CloudStream core build.
  KDrive loads real CloudStream `.cs3` extensions against it at runtime.
  The corresponding CloudStream source is available at the URL above.

## QuickJS for Android / quickjs-kt

- Project: https://github.com/dokar3/quickjs-kt
- License: MIT
- Usage: `app/libs/quickjs-kt-android-1.0.5-nuvio.aar` provides the JavaScript
  engine used by some CloudStream extensions.

## NiceHttp

- Project: https://github.com/Blatzar/NiceHttp
- License: MIT
- Usage: CloudStream extension HTTP layer, resolved from JitPack.

## TDLib

- Project: https://github.com/tdlib/td
- License: Boost Software License 1.0
- Usage: Telegram MTProto client used for the Telegram-backed cloud drive.
