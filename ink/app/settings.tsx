import { Screen, Text, Toggle, useAction } from "ink";
import { type Settings, settings, useSettings } from "../lib/settings";

export default function SettingsScreen() {
  const saved = useSettings();
  const save = useAction((change: Partial<Settings>) =>
    settings.update((current) => ({ ...current, ...change })),
  );

  return (
    <Screen title="Settings">
      {saved && (
        <>
          <Toggle
            label="Hide list images"
            value={saved.hideListImages}
            onChange={(hideListImages) => save.run({ hideListImages })}
          />
          <Toggle
            label="Hide player image"
            value={saved.hidePlayingImage}
            onChange={(hidePlayingImage) => save.run({ hidePlayingImage })}
          />
        </>
      )}
      {save.status === "error" && <Text>{save.error.message}</Text>}
    </Screen>
  );
}
