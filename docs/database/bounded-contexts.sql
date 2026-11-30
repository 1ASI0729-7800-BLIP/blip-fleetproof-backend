-- Group application tables by bounded context.
SELECT CASE
  WHEN table_name = 'users' THEN 'User Management'
  WHEN table_name = 'subscriptions' THEN 'Subscription Management'
  WHEN table_name = 'vehicles' THEN 'Vehicle Information'
  WHEN table_name = 'vehicle_reports' THEN 'Report Management'
  WHEN table_name IN ('monitoring', 'alerts') THEN 'Vehicle Monitoring'
  WHEN table_name IN ('fleets', 'resolution_cases', 'case_activities') THEN 'Fleet Management'
  WHEN table_name IN ('telemetry_devices', 'telemetry_readings') THEN 'Vehicle Telemetry'
  ELSE 'Shared / Unclassified'
END AS bounded_context, table_name
FROM information_schema.tables
WHERE table_schema = 'blip'
ORDER BY bounded_context, table_name;
