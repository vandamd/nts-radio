# NTS Radio (Light SDK)

The same app as [`ink/`](../ink), built with the [Light SDK](https://github.com/lightphone/light-sdk) v0.3.0.

## Build

Run these from the repository root:

```sh
git submodule update --init
export ANDROID_HOME=~/Library/Android/sdk
./gradlew :tool:assembleDebug
```

## Run on the LightOS emulator

Follow the SDK's [system app guide](../sdk/docs/system_app/README.md). On Android 14 images, also allowlist LightOS's privileged permissions or it won't boot:

```xml
<!-- /system/etc/permissions/privapp-permissions-lightos-emulator.xml -->
<permissions>
    <privapp-permissions package="com.thelightphone.sdk.emulator">
        <permission name="android.permission.MEDIA_CONTENT_CONTROL"/>
        <permission name="android.permission.DELETE_PACKAGES"/>
    </privapp-permissions>
</permissions>
```

Set `serverPackage` in `lighttool.toml` to `com.thelightphone.sdk.emulator`, then:

```sh
./gradlew :tool:installDebug -DlightSdk.allowAltServerPackage=true
```

Set `serverPackage` back to `com.lightos` before committing.
