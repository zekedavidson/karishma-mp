"""Run real ETL and train the six models through the admin API."""
import os
import sys
import httpx
from db import ROOT

base = 'http://127.0.0.1:' + os.getenv('SERVER_PORT', '8080')
with httpx.Client(base_url=base, timeout=900) as client:
    response = client.get('/health'); response.raise_for_status()
    print('Backend health:', response.json())
    response = httpx.get(os.environ.get('ML_SERVICE_URL','http://127.0.0.1:8001') + '/health', headers={'X-Internal-Key': os.environ['ML_INTERNAL_KEY']})
    response.raise_for_status(); print('ML health:', response.json())
    response = client.post('/api/auth/login', json={'email':'admin@spp.local', 'password':os.environ['DEMO_PASSWORD']})
    response.raise_for_status()
    client.headers['Authorization'] = 'Bearer ' + response.json()['token']
    response = client.post('/api/admin/etl/run'); response.raise_for_status()
    print('ETL:', response.json(), flush=True)
    response = client.post('/api/admin/models/train')
    if response.is_error:
        print(response.text)
    response.raise_for_status()
    result = response.json()
    print('Model version:', result['model_version'])
    for cp, metrics in result['metrics_by_checkpoint'].items():
        print('Week', cp, 'regressor', metrics['regressor'], 'classifier', metrics['classifier'],
              'MAE', metrics['regression'][metrics['regressor']]['mae'], 'validation recall', metrics['validation_recall'])
