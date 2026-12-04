# NTS Radio (Light SDK)

The same app as [`../ink`](../ink), built with the [Light SDK](https://github.com/lightphone/light-sdk) v0.3.0. The tool lives in `tool/`; the SDK is a submodule in `sdk/`.

## Build

```sh
git submodule update --init
export ANDROID_HOME=~/Library/Android/sdk
./gradlew :tool:assembleDebug
```

## Run on the LightOS emulator

Set up an emulator with LightOS as a system app by following the SDK's [system app guide](sdk/docs/system_app/README.md). On Android 14 images, LightOS also needs its privileged permissions allowlisted, or the emulator won't finish booting:

```xml
<!-- /system/etc/permissions/privapp-permissions-lightos-emulator.xml -->
<permissions>
    <privapp-permissions package="com.thelightphone.sdk.emulator">
        <permission name="android.permission.MEDIA_CONTENT_CONTROL"/>
        <permission name="android.permission.DELETE_PACKAGES"/>
    </privapp-permissions>
</permissions>
```

Then switch `serverPackage` in `tool/lighttool.toml` to `com.thelightphone.sdk.emulator` and build with:

```sh
./gradlew :tool:installDebug -DlightSdk.allowAltServerPackage=true
```

Set `serverPackage` back to `com.lightos` before committing.

## Differences from the Ink version

- LightOS plays the audio as a detached session, so it continues after leaving the tool. The Light SDK's media metadata has no artwork field, so only the station and show names are passed to LightOS.
- The Light SDK has no "now playing" icon, so the tool bundles the same graphic EQ icon as the Ink version.
- Light's build server reads `gradle.properties` and `tool/` from the root of a repository, so submitting this tool needs those at the root of its own repository.
