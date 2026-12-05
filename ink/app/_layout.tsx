import { usePlayer } from "@ink/audio";
import { offlineImages } from "@ink/network/images";
import { navigate, Slot } from "ink";
import { useEffect, useReducer, useState } from "react";
import { fetchLiveProgrammes, fetchMixtapeTitles } from "../lib/nts";
import { queueItem, type Radio, RadioContext } from "../lib/radio";
import { settings } from "../lib/settings";
import {
  findStream,
  type MixtapeTitles,
  type Programmes,
  type RadioStream,
  STREAMS,
} from "../lib/streams";

const REFRESH_INTERVAL = 60_000;

let firstLoad:
  | {
      programmes: Promise<Programmes>;
      mixtapeTitles: Promise<MixtapeTitles>;
      details: Promise<unknown>;
    }
  | undefined;

/** Station details start loading as the app first renders, so the playing screen can open complete. */
function loadFirstDetails() {
  if (!firstLoad) {
    const programmes = fetchLiveProgrammes();
    const mixtapeTitles = fetchMixtapeTitles();
    firstLoad = {
      programmes,
      mixtapeTitles,
      details: Promise.allSettled([programmes, mixtapeTitles]),
    };
  }
  return firstLoad;
}

/** Keeps the current details when a load returns the same ones, so nothing re-renders. */
const latest = <T,>(current: T, next: T) =>
  JSON.stringify(current) === JSON.stringify(next) ? current : next;

/** Uses `first`, then reloads every minute, keeping the last result when the network fails. */
function useRefreshed<T>(first: Promise<T>, load: () => Promise<T>, initial: T) {
  const [value, update] = useReducer(latest<T>, initial);
  // Bumping the request count reloads straight away and restarts the interval.
  const [requests, refresh] = useReducer((count: number) => count + 1, 0);
  useEffect(() => {
    first.then(update, () => undefined);
  }, [first]);
  useEffect(() => {
    const reload = () => {
      load().then(update, () => undefined);
    };
    if (requests > 0) reload();
    const interval = setInterval(reload, REFRESH_INTERVAL);
    return () => clearInterval(interval);
  }, [load, requests]);
  return [value, refresh] as const;
}

export default function Layout() {
  const player = usePlayer({ session: "nts", mode: "detached" });
  const first = loadFirstDetails();
  const [programmes, refreshProgrammes] = useRefreshed<Programmes>(
    first.programmes,
    fetchLiveProgrammes,
    {},
  );
  const [mixtapeTitles] = useRefreshed<MixtapeTitles>(first.mixtapeTitles, fetchMixtapeTitles, {});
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

  // Built from the player's stable commands so the React Compiler can memoize them and player state
  // changes don't re-render the station list. It won't compile `try`/`finally`, hence the promise chain.
  const { setQueue, play: start } = player;
  async function play(next: RadioStream) {
    setChosen(next);
    setStarting(true);
    // Reloading the queue drops any buffered audio, so playback starts at the live edge.
    await setQueue([queueItem(next, programmes, mixtapeTitles)])
      .then(() => start())
      .finally(() => setStarting(false));
  }
  async function open(next: RadioStream) {
    // Playback errors are shown on the playing screen.
    play(next).catch(() => undefined);
    // Open once the station's details and settings have loaded. Ink then holds the new screen
    // until its cover loads, so it appears complete with only the audio still loading.
    await Promise.all([first.details, settings.get().catch(() => undefined)]);
    navigate("/playing");
  }
  const radio: Radio = { player, programmes, mixtapeTitles, stream, starting, open, play };

  return (
    <RadioContext.Provider value={radio}>
      <Slot />
    </RadioContext.Provider>
  );
}
