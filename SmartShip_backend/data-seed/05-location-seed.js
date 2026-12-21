// ==============================================================================
// 05. Location Service Seed (MongoDB: smartship_location.driver_locations)
// ==============================================================================
db = db.getSiblingDB('smartship_location');

const now = new Date();
const records = [
  {
    _id: 'seed-loc-104-1',
    driverId: '104',
    latitude: 10.7769,
    longitude: 106.7009,
    timestamp: new Date(now.getTime() - 10 * 60 * 1000)
  },
  {
    _id: 'seed-loc-104-2',
    driverId: '104',
    latitude: 10.7798,
    longitude: 106.6990,
    timestamp: new Date(now.getTime() - 5 * 60 * 1000)
  },
  {
    _id: 'seed-loc-104-3',
    driverId: '104',
    latitude: 10.7825,
    longitude: 106.6958,
    timestamp: now
  }
];

records.forEach((doc) => {
  db.driver_locations.updateOne({ _id: doc._id }, { $setOnInsert: doc }, { upsert: true });
});

print('Seeded MongoDB driver_locations: ' + db.driver_locations.countDocuments() + ' documents');
