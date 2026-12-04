import "@ink/network";

// Screenshots show NTS Live 1 twenty minutes into a 16:00–17:00 show.
const NOW = Date.parse("2026-12-04T16:20:00Z");

const LIVE = {
  results: [
    {
      channel_name: "1",
      now: {
        broadcast_title: "SHANNEN SP",
        start_timestamp: "2026-12-04T16:00:00Z",
        end_timestamp: "2026-12-04T17:00:00Z",
        embeds: {
          details: {
            media: {
              picture_medium_large:
                "https://media2.ntslive.co.uk/resize/800x800/e6c6eb98-5123-4563-89b0-08e64d95f8b5_1717718400.jpeg",
            },
          },
        },
      },
    },
  ],
};

const MIXTAPE_TITLES = [
  { poolside: "The Big Happy Show, 27 Aug 2024" },
  { feelings: "WhoDis, 02 Dec 2020" },
].flatMap((entry) =>
  Object.entries(entry).map(([alias, title]) => ({
    document: { fields: { mixtape_alias: { stringValue: alias }, title: { stringValue: title } } },
  })),
);

const json = (body: typeof LIVE | typeof MIXTAPE_TITLES) =>
  new Response(JSON.stringify(body), { headers: { "Content-Type": "application/json" } });

/** Freezes the clock and answers NTS requests with fixed details, so exports are repeatable. */
export default async function setup() {
  Date.now = () => NOW;
  globalThis.fetch = async (input) =>
    String(input instanceof Request ? input.url : input).startsWith("https://www.nts.live/")
      ? json(LIVE)
      : json(MIXTAPE_TITLES);
}
