from fastapi.testclient import TestClient

from app.config.settings import Settings
from app.main import create_app


def client_for(environment: str) -> TestClient:
    # _env_file=None: the tests must not depend on the developer's own .env
    return TestClient(create_app(Settings(_env_file=None, environment=environment)))


def test_health_says_the_service_is_up():
    response = client_for("production").get("/health")

    assert response.status_code == 200
    assert response.json() == {"status": "UP"}


def test_api_docs_are_hidden_in_production():
    client = client_for("production")

    assert client.get("/docs").status_code == 404
    assert client.get("/openapi.json").status_code == 404


def test_api_docs_are_available_in_development():
    client = client_for("development")

    assert client.get("/docs").status_code == 200
    assert client.get("/openapi.json").status_code == 200
