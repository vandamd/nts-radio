import fourToTheFloor from "../assets/streams/4-to-the-floor.png";
import hipHop from "../assets/streams/100-percent-hip-hop.png";
import expansions from "../assets/streams/expansions.png";
import feelings from "../assets/streams/feelings.png";
import fieldRecordings from "../assets/streams/field-recordings.png";
import islandTime from "../assets/streams/island-time.png";
import labyrinth from "../assets/streams/labyrinth.png";
import live1 from "../assets/streams/live-1.png";
import live2 from "../assets/streams/live-2.png";
import memoryLane from "../assets/streams/memory-lane.png";
import otaku from "../assets/streams/otaku.png";
import poolside from "../assets/streams/poolside.png";
import rapHouse from "../assets/streams/rap-house.png";
import sheetMusic from "../assets/streams/sheet-music.png";
import slowFocus from "../assets/streams/slow-focus.png";
import sweat from "../assets/streams/sweat.png";
import thePit from "../assets/streams/the-pit.png";
import theTube from "../assets/streams/the-tube.png";

export type RadioStream = {
  id: string;
  title: string;
  url: string;
  /** Bundled square artwork shown in the stream list. */
  artwork: string;
} & (
  | { kind: "live"; channel: 1 | 2 }
  | { kind: "mixtape"; alias: string; playingArtworkUrl: string }
);

export interface LiveProgramme {
  artworkUrl: string | null;
  channel: 1 | 2;
  endTime: string;
  startTime: string;
  title: string;
}

export type Programmes = Partial<Record<1 | 2, LiveProgramme>>;
/** The current title of each mixtape, keyed by alias. */
export type MixtapeTitles = Partial<Record<string, string>>;

const cover = (file: string) => `https://media2.ntslive.co.uk/resize/800x800/${file}`;

export const STREAMS: readonly RadioStream[] = [
  {
    kind: "live",
    id: "live-1",
    channel: 1,
    title: "NTS Live 1",
    artwork: live1,
    url: "https://stream-relay-geo.ntslive.net/stream",
  },
  {
    kind: "live",
    id: "live-2",
    channel: 2,
    title: "NTS Live 2",
    artwork: live2,
    url: "https://stream-relay-geo.ntslive.net/stream2",
  },
  {
    kind: "mixtape",
    id: "mixtape-poolside",
    alias: "poolside",
    title: "Poolside",
    artwork: poolside,
    url: "https://stream-mixtape-geo.ntslive.net/mixtape4",
    playingArtworkUrl: cover("cf5afb01-5a68-4fa0-a1c6-415b35d09ed6_1542931200.jpeg"),
  },
  {
    kind: "mixtape",
    id: "mixtape-slow-focus",
    alias: "slow-focus",
    title: "Slow Focus",
    artwork: slowFocus,
    url: "https://stream-mixtape-geo.ntslive.net/mixtape",
    playingArtworkUrl: cover("01f7cbe6-235f-4e33-8f2f-70152c91edf1_1542931200.jpeg"),
  },
  {
    kind: "mixtape",
    id: "mixtape-100-percent-hip-hop",
    alias: "100-percent-hip-hop",
    title: "Low Key",
    artwork: hipHop,
    url: "https://stream-mixtape-geo.ntslive.net/mixtape2",
    playingArtworkUrl: cover("b667c612-1ef6-4bfd-ae87-0cec0a19629d_1626307200.jpeg"),
  },
  {
    kind: "mixtape",
    id: "mixtape-memory-lane",
    alias: "memory-lane",
    title: "Memory Lane",
    artwork: memoryLane,
    url: "https://stream-mixtape-geo.ntslive.net/mixtape6",
    playingArtworkUrl: cover("f889399d-6277-46e2-9be9-840bbdd25cc5_1560470400.jpeg"),
  },
  {
    kind: "mixtape",
    id: "mixtape-4-to-the-floor",
    alias: "4-to-the-floor",
    title: "4 To The Floor",
    artwork: fourToTheFloor,
    url: "https://stream-mixtape-geo.ntslive.net/mixtape5",
    playingArtworkUrl: cover("c3bad52d-418b-4bf6-aff5-eea3b9ff1186_1542931200.jpeg"),
  },
  {
    kind: "mixtape",
    id: "mixtape-island-time",
    alias: "island-time",
    title: "Island Time",
    artwork: islandTime,
    url: "https://stream-mixtape-geo.ntslive.net/mixtape21",
    playingArtworkUrl: cover("68541b02-903c-4caf-bba2-538d0b9bfedc_1590451200.jpeg"),
  },
  {
    kind: "mixtape",
    id: "mixtape-the-tube",
    alias: "the-tube",
    title: "The Tube",
    artwork: theTube,
    url: "https://stream-mixtape-geo.ntslive.net/mixtape26",
    playingArtworkUrl: cover("f3657c6b-aa6b-4ad9-9c12-d9e9cbe7f68d_1626220800.jpeg"),
  },
  {
    kind: "mixtape",
    id: "mixtape-sheet-music",
    alias: "sheet-music",
    title: "Sheet Music",
    artwork: sheetMusic,
    url: "https://stream-mixtape-geo.ntslive.net/mixtape35",
    playingArtworkUrl: cover("fe3dc346-2549-44cc-96c7-c3117056aa74_1668038400.jpeg"),
  },
  {
    kind: "mixtape",
    id: "mixtape-feelings",
    alias: "feelings",
    title: "Feelings",
    artwork: feelings,
    url: "https://stream-mixtape-geo.ntslive.net/mixtape27",
    playingArtworkUrl: cover("53026366-cf7c-4a57-af5c-c894d2375dc6_1626220800.jpeg"),
  },
  {
    kind: "mixtape",
    id: "mixtape-expansions",
    alias: "expansions",
    title: "Expansions",
    artwork: expansions,
    url: "https://stream-mixtape-geo.ntslive.net/mixtape3",
    playingArtworkUrl: cover("acc3ad65-05bd-495d-90cb-f5d81221464b_1542931200.jpeg"),
  },
  {
    kind: "mixtape",
    id: "mixtape-rap-house",
    alias: "rap-house",
    title: "Rap House",
    artwork: rapHouse,
    url: "https://stream-mixtape-geo.ntslive.net/mixtape22",
    playingArtworkUrl: cover("916a2aa3-dcc5-4eb6-abea-b2f1914fb49a_1590451200.jpeg"),
  },
  {
    kind: "mixtape",
    id: "mixtape-labyrinth",
    alias: "labyrinth",
    title: "Labyrinth",
    artwork: labyrinth,
    url: "https://stream-mixtape-geo.ntslive.net/mixtape31",
    playingArtworkUrl: cover("4ce92a36-4942-4f35-9cc4-1d3e6c2be746_1638230400.jpeg"),
  },
  {
    kind: "mixtape",
    id: "mixtape-sweat",
    alias: "sweat",
    title: "Sweat",
    artwork: sweat,
    url: "https://stream-mixtape-geo.ntslive.net/mixtape24",
    playingArtworkUrl: cover("f0c77a19-670b-4979-ac6e-e93f6089b5bc_1622592000.png"),
  },
  {
    kind: "mixtape",
    id: "mixtape-otaku",
    alias: "otaku",
    title: "Otaku",
    artwork: otaku,
    url: "https://stream-mixtape-geo.ntslive.net/mixtape36",
    playingArtworkUrl: cover("0c693fdb-544c-4b85-9679-3268afa3a273_1668038400.jpeg"),
  },
  {
    kind: "mixtape",
    id: "mixtape-the-pit",
    alias: "the-pit",
    title: "The Pit",
    artwork: thePit,
    url: "https://stream-mixtape-geo.ntslive.net/mixtape34",
    playingArtworkUrl: cover("9c9efb53-ce34-4a5e-997b-f8251be464a1_1668038400.jpeg"),
  },
  {
    kind: "mixtape",
    id: "mixtape-field-recordings",
    alias: "field-recordings",
    title: "Field Recordings",
    artwork: fieldRecordings,
    url: "https://stream-mixtape-geo.ntslive.net/mixtape23",
    playingArtworkUrl: cover("807d8db6-049d-4eeb-8515-57c02b251e73_1622592000.png"),
  },
];

export const findStream = (id: string | undefined) =>
  STREAMS.find((stream) => stream.id === id) ?? null;
