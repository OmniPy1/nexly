export const CHAR_LIMIT = 280;

export function makeId(prefix: string) {
  return `${prefix}-${Math.random().toString(36).slice(2, 10)}`;
}

export function relTime(ts: number, now = Date.now()) {
  const delta = Math.max(1, Math.round((now - ts) / 1000));
  if (delta < 60) return `${delta}s`;
  const minutes = Math.round(delta / 60);
  if (minutes < 60) return `${minutes}m`;
  const hours = Math.round(minutes / 60);
  if (hours < 24) return `${hours}h`;
  const days = Math.round(hours / 24);
  return `${days}d`;
}
