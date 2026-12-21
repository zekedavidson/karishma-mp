"""Loopback-only ML API. Run with python -m uvicorn app:app --host 127.0.0.1 --port 8001."""
import os
import secrets
import threading
from datetime import date
from typing import Literal
from fastapi import FastAPI, Header, HTTPException, Depends
from pydantic import BaseModel, Field, ConfigDict
import training

app = FastAPI(title="SPP internal model service", docs_url=None, redoc_url=None, openapi_url=None)
train_lock = threading.Lock()


def internal_key(x_internal_key: str = Header(default="")):
    expected = os.getenv("ML_INTERNAL_KEY", "")
    if not expected or not secrets.compare_digest(expected, x_internal_key):
        raise HTTPException(status_code=403, detail="Access denied")


@app.get("/health", dependencies=[Depends(internal_key)])
def health():
    return {"status": "ok", "service": "spp-ml"}


class Item(BaseModel):
    model_config = ConfigDict(extra='forbid', allow_inf_nan=False)
    key: str
    features: dict[str, float | None]


class TrainingRow(BaseModel):
    model_config = ConfigDict(extra='forbid', allow_inf_nan=False)
    checkpoint_week: Literal[0, 4, 6, 8, 10, 12]
    term_id: int
    term_start: date | None = None
    section: str
    features: dict[str, float | None]
    final_score: float = Field(ge=0, le=100)


class TrainRequest(BaseModel):
    rows: list[TrainingRow]
    at_risk_below: float = Field(default=50, ge=1, le=100)


class PredictRequest(BaseModel):
    checkpoint_week: Literal[0, 4, 6, 8, 10, 12]
    items: list[Item]


def check_features(rows):
    for row in rows:
        if set(row.features) - set(training.FEATURES):
            raise HTTPException(422, 'Unknown feature name')


@app.post('/train', dependencies=[Depends(internal_key)])
def train(request: TrainRequest):
    check_features(request.rows)
    if not train_lock.acquire(blocking=False):
        raise HTTPException(409, 'Training is already running')
    try:
        return training.train_all([r.model_dump(mode='json') for r in request.rows], request.at_risk_below)
    except ValueError as exc:
        raise HTTPException(422, str(exc)) from exc
    finally:
        train_lock.release()


@app.post('/predict', dependencies=[Depends(internal_key)])
def predict(request: PredictRequest):
    check_features(request.items)
    try:
        bundle = training.load_bundle(request.checkpoint_week)
        return training.predict(bundle, [r.model_dump() for r in request.items])
    except FileNotFoundError as exc:
        raise HTTPException(409, 'Train models first') from exc


@app.get('/models', dependencies=[Depends(internal_key)])
def models():
    return training.models()
