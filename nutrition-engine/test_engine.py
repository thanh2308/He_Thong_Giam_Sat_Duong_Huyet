import pytest
from fastapi import HTTPException
from fastapi.testclient import TestClient
from main import app, calculate, Item

client = TestClient(app)


def test_grams_scale_nutrients():
    a = calculate([Item(food_id="rice", grams=100)], [])
    b = calculate([Item(food_id="rice", grams=150)], [])
    assert b["carbs"] == pytest.approx(a["carbs"] * 1.5, abs=0.01)
    assert b["kcal"] == pytest.approx(a["kcal"] * 1.5)


def test_allergy_and_missing_food_are_rejected():
    for food, allergies in [("tofu", ["soy"]), ("unknown", [])]:
        with pytest.raises(HTTPException):
            calculate([Item(food_id=food, grams=100)], allergies)


@pytest.mark.parametrize("low,high,allergies", [(40, 65, []), (30, 50, ["soy"])])
def test_plans_meet_all_constraints(low, high, allergies):
    response = client.post("/recommend", json={"carb_min": low, "carb_max": high, "kcal_min": 400, "kcal_max": 650, "allergies": allergies})
    assert response.status_code == 200
    plans = response.json()["plans"]
    assert len(plans) == 3
    for plan in plans:
        assert low <= plan["carbs"] <= high
        assert 400 <= plan["kcal"] <= 650
        assert plan["protein"] >= 20
        assert all(not set(item["allergens"]) & set(allergies) for item in plan["items"])


def test_infeasible_constraints_return_no_plan():
    response = client.post("/recommend", json={"carb_min": 140, "carb_max": 150, "kcal_min": 100, "kcal_max": 110})
    assert response.status_code == 200
    assert response.json()["plans"] == []


def test_unknown_allergy_and_invalid_inputs():
    assert client.post("/calculate", json={"items": [{"food_id": "rice", "grams": -1}]}).status_code == 422
    assert client.post("/calculate", json={"items": [{"food_id": "rice", "grams": 100}], "allergies": ["unknown"]}).status_code == 422
    assert client.post("/recommend", json={"carb_min": 65, "carb_max": 40, "kcal_min": 400, "kcal_max": 650}).status_code == 422
