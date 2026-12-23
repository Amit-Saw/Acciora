-- Atomically refreshes rider location metadata, freshness and GEO index.
-- KEYS: location hash, GEO sorted set, sequence counter, freshness marker, last-seen sorted set
-- ARGV: rider id, latitude, longitude, client timestamp (ISO-8601 or empty), server millis, freshness ttl millis
local storedClientTs = redis.call('HGET', KEYS[1], 'clientTs')
if ARGV[4] ~= '' and storedClientTs and storedClientTs ~= '' and ARGV[4] < storedClientTs then
  return {0}
end

local latitude = tonumber(ARGV[2])
local sequence = redis.call('INCR', KEYS[3])
redis.call('HSET', KEYS[1], 'lat', ARGV[2], 'lng', ARGV[3], 'receivedAt', ARGV[5], 'clientTs', ARGV[4],
  'sequence', sequence)
redis.call('SET', KEYS[4], ARGV[5], 'PX', ARGV[6])
redis.call('ZADD', KEYS[5], ARGV[5], ARGV[1])

-- Redis GEO supports roughly -85.05112878..85.05112878 latitude. Metadata is always kept,
-- but unsupported coordinates must never be silently clamped into the GEO index.
if latitude >= -85.05112878 and latitude <= 85.05112878 then
  redis.call('GEOADD', KEYS[2], ARGV[3], ARGV[2], ARGV[1])
else
  -- A fresh out-of-range location must not leave the rider at an old GEO position.
  redis.call('ZREM', KEYS[2], ARGV[1])
end

return {sequence, ARGV[5]}
