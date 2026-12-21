db = db.getSiblingDB('smartship_location');
db.createCollection('driver_locations');
db.driver_locations.createIndex({ driverId: 1, timestamp: -1 }, { name: 'idx_driver_timestamp' });
db.driver_locations.createIndex({ timestamp: 1 }, { expireAfterSeconds: 604800, name: 'idx_location_ttl_7d' });
