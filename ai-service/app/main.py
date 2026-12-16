import os

from fastapi import FastAPI
from app.api.analysis import router as analysis_router
from app.api.anomaly import router as anomaly_router

app = FastAPI(title="DevPulse AI Service", version="0.1.0")
app.include_router(analysis_router)
app.include_router(anomaly_router)


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "UP", "service": "ai-service"}


@app.get("/ready")
def ready() -> dict[str, str]:
    return {"status": "READY", "service": "ai-service"}


def configure_tracing() -> None:
    """Enable OTLP tracing only when a collector is explicitly configured."""
    if os.getenv("OTEL_ENABLED", "false").strip().lower() not in {"1", "true", "yes"}:
        return

    from opentelemetry import trace
    from opentelemetry.exporter.otlp.proto.http.trace_exporter import OTLPSpanExporter
    from opentelemetry.instrumentation.fastapi import FastAPIInstrumentor
    from opentelemetry.sdk.resources import Resource
    from opentelemetry.sdk.trace import TracerProvider
    from opentelemetry.sdk.trace.export import BatchSpanProcessor

    resource = Resource.create({
        "service.name": os.getenv("OTEL_SERVICE_NAME", "devpulse-ai-service"),
        "deployment.environment": os.getenv("OTEL_DEPLOYMENT_ENVIRONMENT", "local"),
    })
    provider = TracerProvider(resource=resource)
    exporter = OTLPSpanExporter(
        endpoint=os.getenv("OTEL_TRACES_ENDPOINT", "http://otel-collector:4318/v1/traces"),
        timeout=5,
    )
    provider.add_span_processor(BatchSpanProcessor(provider=provider, span_exporter=exporter))
    trace.set_tracer_provider(provider)
    FastAPIInstrumentor.instrument_app(app, tracer_provider=provider)


configure_tracing()
