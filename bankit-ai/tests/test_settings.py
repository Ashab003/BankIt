import pytest
from pydantic import ValidationError

from app.config.settings import Settings


def test_production_is_the_default(monkeypatch):
    monkeypatch.delenv("BANKIT_AI_ENVIRONMENT", raising=False)

    assert Settings(_env_file=None).environment == "production"


def test_settings_are_read_from_environment_variables(monkeypatch):
    monkeypatch.setenv("BANKIT_AI_LOG_LEVEL", "WARNING")

    assert Settings(_env_file=None).log_level == "WARNING"


def test_a_wrong_value_stops_the_startup(monkeypatch):
    monkeypatch.setenv("BANKIT_AI_ENVIRONMENT", "prodution")

    with pytest.raises(ValidationError):
        Settings(_env_file=None)
