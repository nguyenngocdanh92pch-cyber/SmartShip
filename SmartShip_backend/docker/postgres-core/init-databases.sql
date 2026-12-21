-- Initialize SmartShip core databases and PostGIS extension
CREATE DATABASE user_db;
CREATE DATABASE user_profiles_db;
CREATE DATABASE shipment_service_db;
CREATE DATABASE notification_service_db;

\connect shipment_service_db;
CREATE EXTENSION IF NOT EXISTS postgis;
