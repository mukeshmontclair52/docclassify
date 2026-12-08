"""
Laya Multilingual Document Classification Sidecar
==================================================
Wraps convaiinnovations/laya-multilingual (mmBERT-base, 322M params, 100+ languages)
and exposes a simple REST API for the Spring Boot app.

Setup:
    pip install fastapi uvicorn transformers torch

Run:
    python laya_service.py
    # or: uvicorn laya_service:app --port 8001
"""

import os
import time
import logging
from typing import List, Dict

import torch
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel
from transformers import AutoTokenizer, AutoModelForSequenceClassification
import torch.nn.functional as F

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
logger = logging.getLogger(__name__)

# ---------------------------------------------------------------------------
# Document categories (must match Java LayaDecisionPrimitive.CATEGORIES)
# ---------------------------------------------------------------------------
SUPPORTED_CATEGORIES = [
    "passport",
    "banking-statement",
    "w2-form",
    "tax-return",
    "kyc-document",
    "loan-application",
    "account-opening",
    "mortgage-application",
    "investment-statement",
    "government-id",
]

# ---------------------------------------------------------------------------
# Model loading
# ---------------------------------------------------------------------------
MODEL_ID = "convaiinnovations/laya-multilingual"

logger.info("Loading Laya multilingual model: %s", MODEL_ID)
t0 = time.time()

try:
    tokenizer = AutoTokenizer.from_pretrained(MODEL_ID)
    model = AutoModelForSequenceClassification.from_pretrained(MODEL_ID)
    model.eval()
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    model.to(device)
    logger.info("Model loaded in %.1fs on %s", time.time() - t0, device)
    MODEL_LOADED = True
except Exception as exc:
    logger.error("Failed to load Laya model: %s. Running in fallback mode.", exc)
    tokenizer = None
    model = None
    MODEL_LOADED = False

# ---------------------------------------------------------------------------
# Fallback: keyword-based zero-shot scorer when model is unavailable
# ---------------------------------------------------------------------------
KEYWORD_SIGNALS: Dict[str, List[str]] = {
    "passport":             ["passport", "nationality", "mrz", "date of birth", "place of birth", "surname"],
    "banking-statement":    ["account statement", "transaction", "balance", "debit", "credit", "iban", "swift"],
    "w2-form":              ["w-2", "wages", "federal income tax withheld", "employer identification", "ein"],
    "tax-return":           ["tax return", "form 1040", "adjusted gross income", "irs", "filing status"],
    "kyc-document":         ["know your customer", "kyc", "identity verification", "aml", "due diligence"],
    "loan-application":     ["loan application", "borrower", "principal amount", "interest rate", "repayment"],
    "account-opening":      ["account opening", "new account", "initial deposit", "account type", "branch"],
    "mortgage-application": ["mortgage", "property address", "appraisal", "ltv", "loan-to-value", "lien"],
    "investment-statement": ["portfolio", "equity", "securities", "dividend", "nav", "fund statement"],
    "government-id":        ["driver", "license", "government id", "id card", "national id", "dob"],
}


def keyword_scores(text: str) -> Dict[str, float]:
    lower = text.lower()
    raw = {cat: sum(1 for kw in kws if kw in lower) for cat, kws in KEYWORD_SIGNALS.items()}
    total = sum(raw.values()) or 1
    return {cat: round(count / total, 4) for cat, count in raw.items()}


# ---------------------------------------------------------------------------
# FastAPI app
# ---------------------------------------------------------------------------
app = FastAPI(title="Laya Multilingual Sidecar", version="1.0.0")


class ClassifyRequest(BaseModel):
    text: str
    categories: List[str] = SUPPORTED_CATEGORIES


class ClassifyResponse(BaseModel):
    scores: Dict[str, float]
    model_used: str
    latency_ms: float


@app.get("/health")
def health():
    return {"status": "ok", "model_loaded": MODEL_LOADED}


@app.post("/classify", response_model=ClassifyResponse)
def classify(req: ClassifyRequest):
    t0 = time.time()

    # Validate categories
    unknown = [c for c in req.categories if c not in SUPPORTED_CATEGORIES]
    if unknown:
        raise HTTPException(status_code=400, detail=f"Unknown categories: {unknown}")

    text = req.text[:2048]  # hard cap

    if MODEL_LOADED and model is not None:
        scores = _laya_scores(text, req.categories)
        model_used = MODEL_ID
    else:
        scores = keyword_scores(text)
        # Filter to requested categories only
        scores = {c: scores.get(c, 0.0) for c in req.categories}
        model_used = "keyword-fallback"

    latency_ms = round((time.time() - t0) * 1000, 1)
    logger.debug("Classified in %.1fms via %s", latency_ms, model_used)

    return ClassifyResponse(scores=scores, model_used=model_used, latency_ms=latency_ms)


def _laya_scores(text: str, categories: List[str]) -> Dict[str, float]:
    """
    Use the Laya model's zero-shot / entailment capability to score each category.

    Strategy: for each category, construct a hypothesis and use the NLI head
    (entailment probability) as the category score. This is the standard
    zero-shot classification approach used by HuggingFace pipelines.
    """
    hypothesis_template = "This document is a {}."
    scores: Dict[str, float] = {}

    with torch.no_grad():
        for cat in categories:
            hypothesis = hypothesis_template.format(cat.replace("-", " "))
            inputs = tokenizer(
                text,
                hypothesis,
                return_tensors="pt",
                truncation=True,
                max_length=512,
                padding=True,
            ).to(device)
            logits = model(**inputs).logits
            # NLI label order: contradiction=0, neutral=1, entailment=2
            probs = F.softmax(logits, dim=-1)[0]
            entailment_score = probs[2].item() if probs.shape[0] >= 3 else probs[-1].item()
            scores[cat] = round(entailment_score, 4)

    # Normalize so scores sum to 1.0
    total = sum(scores.values()) or 1.0
    return {cat: round(s / total, 4) for cat, s in scores.items()}


if __name__ == "__main__":
    import uvicorn
    port = int(os.environ.get("LAYA_PORT", "8001"))
    uvicorn.run(app, host="0.0.0.0", port=port, log_level="info")
