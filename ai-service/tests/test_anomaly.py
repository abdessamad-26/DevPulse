from app.detectors.anomaly import mad_anomaly, z_score_anomaly


def test_flags_clear_outlier():
    result = z_score_anomaly([10, 11, 9, 10, 12, 10, 11], 50)
    assert result["is_anomaly"] is True
    assert result["z_score"] > 3.0


def test_does_not_flag_normal_value():
    assert z_score_anomaly([10, 11, 9, 10, 12, 10, 11], 10.5)["is_anomaly"] is False


def test_handles_insufficient_history():
    result = z_score_anomaly([5.0], 100.0)
    assert result["is_anomaly"] is False
    assert "Not enough history" in result["reason"]


def test_handles_zero_variance_history():
    assert z_score_anomaly([10.0, 10.0, 10.0], 10.0)["is_anomaly"] is False
    result = z_score_anomaly([10.0, 10.0, 10.0], 15.0)
    assert result["is_anomaly"] is True
    assert result["z_score"] is None
    assert "unbounded z-score" in result["reason"]


def test_respects_custom_threshold():
    history = [10, 11, 9, 10, 12, 10, 11]
    assert z_score_anomaly(history, 15, threshold=1.0)["is_anomaly"] is True
    assert z_score_anomaly(history, 15, threshold=10.0)["is_anomaly"] is False


def test_mad_detects_anomaly_with_contaminated_history():
    history = [10, 10, 10, 10, 11, 1000]
    assert z_score_anomaly(history, 20, threshold=3.0)["is_anomaly"] is False
    result = mad_anomaly(history, 20)
    assert result["is_anomaly"] is True
    assert result["z_score"] > 3.5
    assert "modified z-score" in result["reason"]


def test_mad_does_not_flag_normal_value_with_contaminated_history():
    result = mad_anomaly([10, 10, 10, 10, 11, 1000], 11)
    assert result["is_anomaly"] is False


def test_mad_handles_zero_mad():
    result = mad_anomaly([10, 10, 10, 10], 12)
    assert result["is_anomaly"] is True
    assert result["z_score"] is None


def test_mad_requires_three_points():
    result = mad_anomaly([1, 2], 100)
    assert result["is_anomaly"] is False
    assert "at least 3" in result["reason"]
