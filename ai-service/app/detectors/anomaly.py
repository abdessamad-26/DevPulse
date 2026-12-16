"""Statistical anomaly detectors: classic z-score and robust MAD score."""
import math
import statistics


def z_score_anomaly(history: list[float], value: float, threshold: float = 3.0) -> dict:
    """Detect outliers using population standard deviation."""
    if len(history) < 2:
        return {
            "is_anomaly": False, "z_score": 0.0, "mean": value, "std_dev": 0.0,
            "reason": "Not enough history to evaluate (need at least 2 points).",
        }

    mean = statistics.mean(history)
    std_dev = statistics.pstdev(history)
    if std_dev == 0:
        is_anomaly = value != mean
        return {
            "is_anomaly": is_anomaly, "z_score": None if is_anomaly else 0.0,
            "mean": mean, "std_dev": std_dev,
            "reason": "History has zero variance; any different value is flagged with an unbounded z-score."
            if is_anomaly else "Value matches constant history.",
        }

    z = (value - mean) / std_dev
    if not math.isfinite(z):
        return {
            "is_anomaly": abs(z) > threshold, "z_score": None, "mean": mean,
            "std_dev": std_dev,
            "reason": "The calculated z-score is unbounded and cannot be represented as a finite JSON number.",
        }
    is_anomaly = abs(z) > threshold
    return {
        "is_anomaly": is_anomaly, "z_score": z, "mean": mean, "std_dev": std_dev,
        "reason": f"|z-score|={abs(z):.2f} {'exceeds' if is_anomaly else 'is within'} threshold {threshold}.",
    }


def mad_anomaly(history: list[float], value: float, threshold: float = 3.5) -> dict:
    """Detect outliers using the modified z-score based on median absolute deviation.

    MAD is resistant to isolated extreme values in the historical window. The
    returned z_score is the modified z-score (not a standard z-score) when this
    method is selected. Mean/std_dev remain descriptive population statistics
    for backwards-compatible response fields.
    """
    mean = statistics.mean(history) if history else value
    std_dev = statistics.pstdev(history) if len(history) > 1 else 0.0
    if len(history) < 3:
        return {
            "is_anomaly": False, "z_score": 0.0, "mean": mean, "std_dev": std_dev,
            "reason": "Not enough history for robust MAD analysis (need at least 3 points).",
        }

    median = statistics.median(history)
    mad = statistics.median([abs(point - median) for point in history])
    if mad == 0:
        is_anomaly = value != median
        return {
            "is_anomaly": is_anomaly, "z_score": None if is_anomaly else 0.0,
            "mean": mean, "std_dev": std_dev,
            "reason": "Historical MAD is zero; a different value is flagged with an unbounded modified z-score."
            if is_anomaly else "Value matches the zero-MAD historical median.",
        }

    score = 0.6744897501960817 * (value - median) / mad
    is_anomaly = abs(score) > threshold
    return {
        "is_anomaly": is_anomaly, "z_score": score, "mean": mean, "std_dev": std_dev,
        "reason": f"|modified z-score|={abs(score):.2f} {'exceeds' if is_anomaly else 'is within'} threshold {threshold}.",
    }
