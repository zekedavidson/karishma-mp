"""Load an EMPTY MySQL database; never drops existing schemas."""
import os
from db import connect, execute_file, ROOT

with connect(root=True) as conn:
    with conn.cursor() as c:
        c.execute("SELECT COUNT(*) n FROM information_schema.tables WHERE table_schema='spp'")
        if c.fetchone()['n']:
            raise SystemExit('spp already has tables. Refusing to overwrite an existing database.')
    # Install audit triggers after loading fake data to avoid 250k unhelpful seed audit rows.
    for name in ['schema.sql', 'seed.sql', '../samples/seed_generated.sql', 'triggers.sql', 'dw_schema.sql', 'etl.sql', 'views.sql']:
        path = ROOT / 'database' / name
        execute_file(conn, path)
        print('Loaded', path.name)
    with conn.cursor() as c:
        for key, default, privileges in [('DB_USER', 'spp_app', 'ALL PRIVILEGES'), ('DB_EVAL_USER', 'spp_eval', 'SELECT')]:
            user = os.getenv(key, default)
            if not user.replace('_', '').isalnum():
                raise ValueError('Database username must be alphanumeric or underscore')
            password = os.environ[key.replace('USER', 'PASSWORD')]
            c.execute(f"CREATE USER IF NOT EXISTS '{user}'@'127.0.0.1' IDENTIFIED BY %s", (password,))
            for schema in ('spp', 'spp_dw'):
                c.execute(f"GRANT {privileges} ON {schema}.* TO '{user}'@'127.0.0.1'")
        c.execute('CALL spp_dw.etl_refresh()')
        while c.nextset(): pass
print('Database and initial ETL ready.')
