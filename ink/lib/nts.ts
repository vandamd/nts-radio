import "@ink/network";
import * as v from "valibot";
import type { MixtapeTitles, Programmes } from "./streams";

const API_URL = "https://www.nts.live/api/v2";
// Public key the NTS mobile app uses to read its Firestore metadata.
const FIRESTORE_API_KEY = "AIzaSyA4Qp5AvHC8Rev72-10-_DY614w_bxUCJU";
const FIRESTORE_QUERY_URL = `https://firestore.googleapis.com/v1/projects/nts-ios-app/databases/(default)/documents:runQuery?key=${FIRESTORE_API_KEY}`;

const NAMED_ENTITIES = new Map([
  ["amp", "&"],
  ["apos", "'"],
  ["gt", ">"],
  ["lt", "<"],
  ["quot", '"'],
]);

const decodeHtmlEntities = (value: string) =>
  value.replace(
    /&(amp|apos|gt|lt|quot|#(\d+)|#x([\da-f]+));/gi,
    (entity, name: string, decimal?: string, hexadecimal?: string) => {
      if (decimal) return String.fromCodePoint(Number(decimal));
      if (hexadecimal) return String.fromCodePoint(Number.parseInt(hexadecimal, 16));
      return NAMED_ENTITIES.get(name.toLowerCase()) ?? entity;
    },
  );

const optionalText = v.fallback(v.nullable(v.string()), null);

const broadcastSchema = v.object({
  broadcast_title: v.string(),
  start_timestamp: v.string(),
  end_timestamp: v.string(),
  embeds: v.fallback(
    v.object({
      details: v.object({
        media: v.object({ picture_medium_large: optionalText, picture_large: optionalText }),
      }),
    }),
    { details: { media: { picture_medium_large: null, picture_large: null } } },
  ),
});

const liveSchema = v.object({
  results: v.array(
    v.object({
      channel_name: v.string(),
      now: v.fallback(v.nullable(broadcastSchema), null),
    }),
  ),
});

const parseLive = v.parser(liveSchema);

export async function fetchLiveProgrammes(): Promise<Programmes> {
  const cacheKey = Math.floor(Date.now() / 60_000);
  const response = await fetch(`${API_URL}/live?cache=${cacheKey}`);
  if (!response.ok) throw new Error(`NTS returned ${response.status}`);

  const programmes: Programmes = {};
  for (const { channel_name, now } of parseLive(await response.json()).results) {
    const channel = channel_name === "1" ? 1 : channel_name === "2" ? 2 : null;
    if (!now || !channel) continue;
    const { media } = now.embeds.details;
    programmes[channel] = {
      artworkUrl: media.picture_medium_large ?? media.picture_large,
      channel,
      endTime: now.end_timestamp,
      startTime: now.start_timestamp,
      title: decodeHtmlEntities(now.broadcast_title),
    };
  }
  return programmes;
}

const mixtapeTitlesSchema = v.array(
  v.object({
    document: v.optional(
      v.object({
        fields: v.object({
          mixtape_alias: v.object({ stringValue: v.string() }),
          title: v.object({ stringValue: v.string() }),
        }),
      }),
    ),
  }),
);

const parseMixtapeTitles = v.parser(mixtapeTitlesSchema);

/** The current title of every mixtape, keyed by alias, from one query of the latest titles. */
export async function fetchMixtapeTitles(): Promise<MixtapeTitles> {
  const response = await fetch(FIRESTORE_QUERY_URL, {
    body: JSON.stringify({
      structuredQuery: {
        select: { fields: [{ fieldPath: "mixtape_alias" }, { fieldPath: "title" }] },
        from: [{ collectionId: "mixtape_titles" }],
        // Mixtapes change titles every hour or two, so recent titles cover every alias.
        limit: 100,
        orderBy: [{ direction: "DESCENDING", field: { fieldPath: "started_at" } }],
      },
    }),
    headers: { "Content-Type": "application/json" },
    method: "POST",
  });
  if (!response.ok) throw new Error(`NTS metadata returned ${response.status}`);

  const titles: MixtapeTitles = {};
  for (const { document } of parseMixtapeTitles(await response.json())) {
    if (!document) continue;
    const { mixtape_alias, title } = document.fields;
    titles[mixtape_alias.stringValue] ??= title.stringValue;
  }
  return titles;
}
