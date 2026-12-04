import { usePlayer } from "@ink/audio";
import { offlineImages } from "@ink/network/images";
import { navigate, Slot } from "ink";
import { useEffect, useReducer, useState } from "react";
import { fetchLiveProgrammes, fetchMixtapeTitles } from "../lib/nts";
import { queueItem, type Radio, RadioContext } from "../lib/radio";
import {
  findStream,
  type MixtapeTitles,
  type Programmes,
  type RadioStream,
  STREAMS,
} from "../lib/streams";

const REFRESH_INTERVAL = 60_000;

// Station details start loading with the app, so the playing screen can open complete.
const firstProgrammes = fetchLiveProgrammes();
const firstMixtapeTitles = fetchMixtapeTitles();
const firstDetails = Promise.allSettled([firstProgrammes, firstMixtapeTitles]);

/** Uses `first`, then reloads every minute, keeping the last result when the network fails. */
function useRefreshed<T>(first: Promise<T>, load: () => Promise<T>, initial: T) {
  const [value, setValue] = useState(initial);
  // Bumping the request count reloads straight away and restarts the interval.
  const [requests, refresh] = useReducer((count: number) => count + 1, 0);
  useEffect(() => {
    first.then(setValue, () => undefined);
  }, [first]);
  useEffect(() => {
    const reload = () => {
      load().then(setValue, () => undefined);
    };
    if (requests > 0) reload();
    const interval = setInterval(reload, REFRESH_INTERVAL);
    return () => clearInterval(interval);
  }, [load, requests]);
  return [value, refresh] as const;
}

export default function Layout() {
  const player = usePlayer({ session: "nts", mode: "detached" });
  const [programmes, refreshProgrammes] = useRefreshed<Programmes>(
    firstProgrammes,
    fetchLiveProgrammes,
    {},
  );
  const [mixtapeTitles] = useRefreshed<MixtapeTitles>(firstMixtapeTitles, fetchMixtapeTitles, {});
  const [chosen, setChosen] = useState<RadioStream | null>(null);
  const [starting, setStarting] = useState(false);
  const { ready, current: item } = player.state;
  const stream = chosen ?? findStream(item?.id);

  // Refresh as soon as the current live show ends so the next one appears on time.
  const liveProgramme = stream?.kind === "live" ? programmes[stream.channel] : undefined;
  useEffect(() => {
    if (!liveProgramme) return;
    const delay = new Date(liveProgramme.endTime).getTime() - Date.now();
    const timeout = setTimeout(refreshProgrammes, Math.max(delay, 0) + 1000);
    return () => clearTimeout(timeout);
  }, [liveProgramme, refreshProgrammes]);

  // Keep every cover on the device so switching stations shows its artwork straight away.
  useEffect(() => {
    const covers: string[] = [];
    for (const entry of STREAMS) {
      const { artwork } = queueItem(entry, programmes, {});
      if (artwork?.startsWith("https://")) covers.push(artwork);
    }
    offlineImages.keep("covers", covers).catch(() => undefined);
  }, [programmes]);

  // Push new show or mixtape titles to the lock screen and notification.
  const { replace } = player;
  useEffect(() => {
    const playing = findStream(item?.id);
    if (!ready || !item || !playing) return;
    const next = queueItem(playing, programmes, mixtapeTitles);
    if (next.artist === item.artist && next.artwork === item.artwork) return;
    replace(item.id, next).catch(() => undefined);
  }, [ready, item, programmes, mixtapeTitles, replace]);

  const radio: Radio = {
    player,
    programmes,
    mixtapeTitles,
    stream,
    starting,
    async open(next: RadioStream) {
      // Playback errors are shown on the playing screen.
      radio.play(next).catch(() => undefined);
      // Open once the station's details have loaded. Ink then holds the new screen until its
      // cover loads, so it appears complete with only the audio still loading.
      await firstDetails;
      navigate("/playing");
    },
    async play(next: RadioStream) {
      setChosen(next);
      setStarting(true);
      try {
        // Reloading the queue drops any buffered audio, so playback starts at the live edge.
        await player.setQueue([queueItem(next, programmes, mixtapeTitles)]);
        await player.play();
      } finally {
        setStarting(false);
      }
    },
  };

  return (
    <RadioContext.Provider value={radio}>
      <Slot />
    </RadioContext.Provider>
  );
}
