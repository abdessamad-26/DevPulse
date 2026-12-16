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
    robust_scale = mad
    scale_method = "MAD"
    if robust_scale == 0:
        # A repeated baseline can make MAD zero even when a small minority of
        # historical observations differ. Fall back to the IQR-derived scale
        # before treating every non-median observation as an outlier.
        ordered = sorted(history)

        def quantile(probability: float) -> float:
            position = (len(ordered) - 1) * probability
            lower = math.floor(position)
            upper = math.ceil(position)
            if lower == upper:
                return ordered[lower]
            fraction = position - lower
            return ordered[lower] + (ordered[upper] - ordered[lower]) * fraction

        robust_scale = (quantile(0.75) - quantile(0.25)) / 1.3489795003921634
        scale_method = "IQR fallback"
    if robust_scale == 0:
        is_anomaly = value != median
        return {
            "is_anomaly": is_anomaly, "z_score": None if is_anomaly else 0.0,
            "mean": mean, "std_dev": std_dev,
            "reason": "Historical MAD and IQR are both zero; a different value is flagged with an unbounded modified z-score."
            if is_anomaly else "Value matches the zero-dispersion historical median.",
        }

    score = (value - median) / robust_scale
    is_anomaly = abs(score) > threshold
    return {
        "is_anomaly": is_anomaly, "z_score": score, "mean": mean, "std_dev": std_dev,
        "reason": f"|robust score ({scale_method})|={abs(score):.2f} {'exceeds' if is_anomaly else 'is within'} threshold {threshold}.",
    }
