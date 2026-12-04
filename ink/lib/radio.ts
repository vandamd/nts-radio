import type { AudioItem, usePlayer } from "@ink/audio";
import { createContext, useContext } from "react";
import type { MixtapeTitles, Programmes, RadioStream } from "./streams";

/** The parts of the player that pages use. */
type Player = Pick<ReturnType<typeof usePlayer>, "state" | "pause">;

export interface Radio {
  player: Player;
  programmes: Programmes;
  mixtapeTitles: MixtapeTitles;
  /** The station shown as playing: the last one chosen, or the player's restored station. */
  stream: RadioStream | null;
  /** True while a chosen station is being loaded into the player. */
  starting: boolean;
  /** Starts a stream and opens the playing screen once the stream's details are ready. */
  open(stream: RadioStream): Promise<void>;
  /** Starts a stream at its live edge. */
  play(stream: RadioStream): Promise<void>;
}

export const RadioContext = createContext<Radio | null>(null);

export function useRadio() {
  const radio = useContext(RadioContext);
  if (!radio) throw new Error("Radio is unavailable");
  return radio;
}

/** What the playing screen, lock screen and notification show for a stream. */
export function queueItem(
  stream: RadioStream,
  programmes: Programmes,
  mixtapeTitles: MixtapeTitles,
): AudioItem {
  const programme = stream.kind === "live" ? programmes[stream.channel] : undefined;
  return {
    id: stream.id,
    src: stream.url,
    title: stream.title,
    artist:
      stream.kind === "live"
        ? (programme?.title ?? "Live now")
        : (mixtapeTitles[stream.alias] ?? "NTS Infinite Mixtapes"),
    album: "NTS Radio",
    artwork:
      stream.kind === "live" ? (programme?.artworkUrl ?? stream.artwork) : stream.playingArtworkUrl,
  };
}
