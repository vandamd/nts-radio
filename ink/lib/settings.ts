import { createStore } from "@ink/store";
import { useSnapshot } from "ink";
import * as v from "valibot";

const settingsSchema = v.object({ hideListImages: v.boolean(), hidePlayingImage: v.boolean() });

export type Settings = v.InferOutput<typeof settingsSchema>;

export const settings = createStore<Settings>({
  key: "nts.settings",
  version: 1,
  initial: { hideListImages: false, hidePlayingImage: false },
  decode: v.parser(settingsSchema),
});

/** Saved settings, or null while they load. Images stay hidden until then so they never flash in. */
export function useSettings() {
  const saved = useSnapshot(settings);
  return saved.status === "ready" ? saved.data : null;
}
