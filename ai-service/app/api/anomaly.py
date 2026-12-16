from fastapi import APIRouter

from app.detectors.anomaly import mad_anomaly, z_score_anomaly
from app.models.anomaly import AnomalyRequest, AnomalyResponse

router = APIRouter(prefix="/api/analysis", tags=["analysis"])


@router.post("/anomalies", response_model=AnomalyResponse)
def detect_anomaly(request: AnomalyRequest) -> AnomalyResponse:
    if request.method == "mad":
        threshold = request.threshold if request.threshold is not None else 3.5
        result = mad_anomaly(request.history, request.value, threshold)
    else:
        threshold = request.threshold if request.threshold is not None else 3.0
        result = z_score_anomaly(request.history, request.value, threshold)
    return AnomalyResponse(**result)
