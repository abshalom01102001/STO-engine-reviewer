import importlib

import pytest

DEVICE_A = "device-aaaa-1111"
DEVICE_B = "device-bbbb-2222"


@pytest.fixture()
def backend(tmp_path, monkeypatch):
    monkeypatch.setenv("CODES_DB_PATH", str(tmp_path / "codes.db"))
    monkeypatch.delenv("DATABASE_URL", raising=False)
    import app as app_module

    importlib.reload(app_module)
    app_module.app.config.update(TESTING=True)
    return app_module


@pytest.fixture()
def client(backend):
    with backend.app.test_client() as test_client:
        yield test_client


def seed_codes(backend, *codes):
    conn = backend.get_db()
    try:
        backend.init_db(conn)
        return backend.insert_codes(conn, codes)
    finally:
        conn.close()


def verify(client, code, device_id=DEVICE_A):
    return client.post(
        "/verify-code",
        json={"code": code, "device_id": device_id},
    )


def test_health_reports_sqlite_storage(client):
    response = client.get("/health")
    assert response.status_code == 200
    assert response.get_json() == {"status": "ok", "storage": "sqlite"}


def test_rejects_malformed_code(client):
    response = verify(client, "NOT-A-CODE")
    assert response.status_code == 400
    assert response.get_json() == {"error": "invalid_code"}


def test_rejects_old_prefixed_code(client):
    response = verify(client, "STCW-AB12-CD34")
    assert response.status_code == 400
    assert response.get_json() == {"error": "invalid_code"}


def test_rejects_missing_device_id(client):
    response = client.post("/verify-code", json={"code": "ABCD-EFGH-JKLM"})
    assert response.status_code == 400
    assert response.get_json() == {"error": "invalid_device"}


def test_rejects_unknown_well_formed_code(client):
    response = verify(client, "ABCD-EFGH-JKLM")
    assert response.status_code == 404
    assert response.get_json() == {"error": "invalid_code"}


def test_accepts_only_preissued_code_and_binds_it_to_one_device(client, backend):
    assert seed_codes(backend, "K7QM-3XPR-W9TD") == 1

    first = verify(client, "K7QM-3XPR-W9TD", DEVICE_A)
    assert first.status_code == 200
    assert first.get_json() == {"success": True}

    same_device = verify(client, "K7QM-3XPR-W9TD", DEVICE_A)
    assert same_device.status_code == 200
    assert same_device.get_json() == {"success": True}

    other_device = verify(client, "K7QM-3XPR-W9TD", DEVICE_B)
    assert other_device.status_code == 409
    assert other_device.get_json() == {"error": "already_used"}


def test_device_status_reports_activation(client, backend):
    seed_codes(backend, "K7QM-3XPR-W9TD")

    before = client.post("/device-status", json={"device_id": DEVICE_A})
    assert before.status_code == 200
    assert before.get_json() == {"activated": False}

    assert verify(client, "K7QM-3XPR-W9TD", DEVICE_A).status_code == 200

    after = client.post("/device-status", json={"device_id": DEVICE_A})
    assert after.status_code == 200
    assert after.get_json() == {"activated": True}


def test_normalizes_spaces_and_case(client, backend):
    seed_codes(backend, "K7QM-3XPR-W9TD")
    response = verify(client, "  k7qm-3xpr-w9td  ")
    assert response.status_code == 200
    assert response.get_json() == {"success": True}


def test_database_stores_hashes_not_plaintext(backend):
    code = "K7QM-3XPR-W9TD"
    seed_codes(backend, code)
    conn = backend.get_db()
    try:
        backend.init_db(conn)
        backend.activate_code(conn, code, DEVICE_A)
        code_rows = conn.execute("SELECT code_hash FROM activation_codes").fetchall()
        device_rows = conn.execute("SELECT device_hash FROM device_activations").fetchall()
    finally:
        conn.close()
    stored_codes = {row[0] for row in code_rows}
    stored_devices = {row[0] for row in device_rows}
    assert code not in stored_codes
    assert DEVICE_A not in stored_devices
    assert backend.hash_code(code) in stored_codes
    assert backend.hash_device(DEVICE_A) in stored_devices


def test_insert_codes_is_idempotent(backend):
    assert seed_codes(backend, "K7QM-3XPR-W9TD") == 1
    assert seed_codes(backend, "K7QM-3XPR-W9TD") == 0


def test_rate_limit_blocks_repeated_attempts(client):
    for _ in range(5):
        response = verify(client, "ABCD-EFGH-JKLM")
        assert response.status_code == 404

    blocked = verify(client, "ABCD-EFGH-JKLM")
    assert blocked.status_code == 429
    assert blocked.get_json() == {"error": "rate_limited"}
