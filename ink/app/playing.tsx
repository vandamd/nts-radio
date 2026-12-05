import { EmptyState, type Playback, PlayingScreen, Screen } from "ink";
import { useEffect, useState } from "react";
import { queueItem, useRadio } from "../lib/radio";
import { useSettings } from "../lib/settings";
import type { LiveProgramme } from "../lib/streams";

/**
 * The time, kept current while a live show is on. The bar is under 1000px wide, so updating every
 * thousandth of the show moves it less than a pixel at a time.
 */
function useNow(programme: LiveProgramme | undefined) {
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    if (!programme) return;
    setNow(Date.now());
    const duration = Date.parse(programme.endTime) - Date.parse(programme.startTime);
    const interval = setInterval(() => setNow(Date.now()), Math.max(1000, duration / 1000));
    return () => clearInterval(interval);
  }, [programme]);
  return now;
}

const clockTime = (time: Date) =>
  `${String(time.getHours()).padStart(2, "0")}:${String(time.getMinutes()).padStart(2, "0")}`;

/** Live shows report progress through the scheduled show rather than the endless stream. */
function showProgress(programme: LiveProgramme, now: number) {
  const start = new Date(programme.startTime);
  const end = new Date(programme.endTime);
  const duration = Math.max(0, end.getTime() - start.getTime());
  return {
    position: Math.max(0, Math.min(duration, now - start.getTime())),
    duration,
    labels: { startLabel: clockTime(start), endLabel: clockTime(end) },
  };
}

export default function Playing() {
  const { player, programmes, mixtapeTitles, stream, starting, play } = useRadio();
  const { state } = player;
  const programme = stream?.kind === "live" ? programmes[stream.channel] : undefined;
  const now = useNow(programme);
  const hideImage = useSettings()?.hidePlayingImage ?? true;
  const [failure, setFailure] = useState<string | null>(null);

  if (!stream) {
    return (
      <Screen>
        {state.ready && (
          <EmptyState title="No stream playing" description="Go back and play something!" />
        )}
      </Screen>
    );
  }

  // Built from the chosen station, so it appears straight away rather than after the queue loads.
  const item = queueItem(stream, programmes, mixtapeTitles);
  const progress = programme ? showProgress(programme, now) : null;
  const playback: Playback = {
    // The stream itself has no duration, so a live show's schedule drives the bar. Without
    // `seek`, the bar cannot be dragged.
    state: {
      ...state,
      loading: starting || state.loading,
      position: progress?.position ?? 0,
      duration: progress?.duration ?? 0,
    },
    async toggle() {
      setFailure(null);
      try {
        if (state.playWhenReady) await player.pause();
        else await play(stream);
      } catch (error) {
        setFailure(error instanceof Error ? error.message : String(error));
      }
    },
  };

  return (
    <PlayingScreen
      image={hideImage ? undefined : item.artwork}
      title={item.title}
      artists={[{ name: failure ?? state.error?.message ?? item.artist ?? "" }]}
      playback={playback}
      progress={progress?.labels ?? false}
      previous={null}
      next={null}
    />
  );
}
