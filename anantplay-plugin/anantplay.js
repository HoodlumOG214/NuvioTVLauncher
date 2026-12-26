// Starred sites in exact priority order
const STARRED_SITES = [
  "movy.sc",
  "popcornmovies.st",
  "sweetfox.st",
  "aurorsscreen.mov",
  "atlantic.st",
  "shuttletv.pk",
  "7movies.mn",
  "arrowtv.net",
  "taroflix.net",
  "chillflix.lol",
  "vivarium.st",
  "svstream.cc",
  "meowtv.ru",
  "ghostflix.st",
  "bingr.st",
  "flixer.gd"
];

const INDEX_URL = "https://raw.githubusercontent.com/anantplay/sources/main/sources.json";

async function getStreams(tmdbId, mediaType, season, episode) {
  let sources = [];
  try {
    const res = await fetch(INDEX_URL);
    if (res.ok) {
      const data = await res.json();
      if (Array.isArray(data)) sources = data;
    }
  } catch (_) {}

  // Filter out adult/blank entries and rank starred sites first
  const filtered = sources.filter(s => s && !s.adult && s.url);
  filtered.sort((a, b) => {
    const idxA = STARRED_SITES.findIndex(h => a.url.toLowerCase().includes(h));
    const idxB = STARRED_SITES.findIndex(h => b.url.toLowerCase().includes(h));
    const rankA = idxA >= 0 ? idxA : 9999;
    const rankB = idxB >= 0 ? idxB : 9999;
    return rankA - rankB;
  });

  // Fallback to raw starred list if index fetch fails
  const finalList = filtered.length > 0
    ? filtered
    : STARRED_SITES.map(host => ({ name: host, url: `https://${host}` }));

  return finalList.map(src => {
    const isDash = src.url.toLowerCase().includes(".mpd");
    const isHls = src.url.toLowerCase().includes(".m3u8");
    return {
      title: src.name || src.url,
      name: src.name || "AnantPlay",
      url: src.url,
      quality: src.quality || "Auto",
      type: isDash ? "dash" : (isHls ? "hls" : "url"),
      headers: src.headers || {}
    };
  });
}

module.exports = { getStreams };
