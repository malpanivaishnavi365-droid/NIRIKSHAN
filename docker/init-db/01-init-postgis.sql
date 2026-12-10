-- Initialize PostGIS extension for spatial queries and geometry support
CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- Log successful initialization
DO $$
BEGIN
    RAISE NOTICE 'PostGIS Extension successfully enabled for NIRIKSHAN Database.';
END $$;
