-- Removes stale GEO and last-seen members, rechecking the latest accepted update
-- so a rider refreshed after the cutoff was computed is never removed.
-- KEYS[1] last-seen sorted set, KEYS[2] GEO sorted set
-- ARGV[1] cutoff millis, ARGV[2] batch size, ARGV[3] rider key prefix
-- Returns the rider ids that were removed.
local stale = redis.call('ZRANGEBYSCORE', KEYS[1], '-inf', ARGV[1], 'LIMIT', 0, ARGV[2])
local removed = {}
for _, riderId in ipairs(stale) do
  local received = redis.call('HGET', ARGV[3] .. riderId .. ':location', 'receivedAt')
  if (not received) or tonumber(received) <= tonumber(ARGV[1]) then
    redis.call('ZREM', KEYS[1], riderId)
    redis.call('ZREM', KEYS[2], riderId)
    removed[#removed + 1] = riderId
  end
end
return removed
