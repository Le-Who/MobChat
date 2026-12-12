export const title = 'When a mob may accept a reply'
export const state = v => {
  if (!v.open) return 'Session closed'
  if (!v.current) return 'Mob record replaced'
  if (!v.owner) return 'Available'
  if (!v.context.includes(v.owner)) return 'Player or mob unavailable'
  return v.queued.includes(v.owner) ? 'Reply queued' : 'Waiting for provider'
}
export const step = (action, from, to) => ({
  Begin: from.owner ? 'replace outdated request' : 'begin request',
  LoseContext: 'player or mob leaves',
  RestoreContext: 'same context returns',
  Close: 'stop server',
  ReplaceState: 'replace mob record',
  Cancel: 'cancel request',
  Arrive: 'receive reply',
  Drain: from.context.includes(from.owner) ? 'apply reply' : 'discard reply',
  Done: 'stay closed'
})[action]
