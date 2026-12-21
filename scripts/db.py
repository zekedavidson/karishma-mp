import os
from pathlib import Path
import pymysql
from dotenv import load_dotenv

ROOT = Path(__file__).resolve().parents[1]
load_dotenv(ROOT / '.env')


def connect(readonly=False, root=False):
    return pymysql.connect(host=os.getenv('DB_HOST', '127.0.0.1'), port=int(os.getenv('DB_PORT', '3307')),
        user=os.getenv('DB_ROOT_USER', 'root') if root else os.getenv('DB_EVAL_USER' if readonly else 'DB_USER', 'spp_app'),
        password=os.getenv('DB_ROOT_PASSWORD', '') if root else os.getenv('DB_EVAL_PASSWORD' if readonly else 'DB_PASSWORD', ''),
        database=None if root else os.getenv('DB_NAME', 'spp'), charset='utf8mb4', autocommit=True,
        ssl={'check_hostname': False},
        cursorclass=pymysql.cursors.DictCursor)


def execute_file(conn, path):
    delimiter, buffer = ';', []
    with Path(path).open(encoding='utf-8') as f, conn.cursor() as cur:
        for line in f:
            if line.strip().startswith('--') or not line.strip():
                continue
            if line.strip().upper().startswith('DELIMITER '):
                delimiter = line.strip().split()[1]
                continue
            buffer.append(line)
            if line.rstrip().endswith(delimiter):
                sql = ''.join(buffer).rstrip()[:-len(delimiter)]
                cur.execute(sql)
                while cur.nextset():
                    pass
                buffer.clear()
    if ''.join(buffer).strip():
        raise ValueError(f'Unterminated SQL in {path}')
