psql -U salat_user -d salat_db -f sql/schema.sql
psql -U salat_user -d salat_db -f sql/missing_tables.sql
psql -U salat_user -d salat_db -f sql/data_test.sql