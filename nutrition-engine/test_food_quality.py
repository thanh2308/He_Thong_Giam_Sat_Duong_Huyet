from copy import deepcopy
import pytest
from food_quality import confidence, validate_food
from main import FOODS
from main import Item, calculate, checked_catalog


def test_reference_catalog_has_explicit_units_and_unknown_provenance():
    assert len(FOODS) == 7
    for food in FOODS:
        validate_food(food)
        assert food["source_record_id"] is None
        assert food["confidence"]["score"] == 70
        assert food["confidence"]["meaning"] == "DOCUMENTATION_COMPLETENESS_NOT_CLINICAL_PROBABILITY"
        assert food["reviewed_by"] is None


@pytest.mark.parametrize("change", [{"carbs": float("nan")}, {"kcal": -1}, {"basis_grams": 1}, {"carbohydrate_definition": "UNKNOWN"}, {"source_url": "javascript:bad"}])
def test_invalid_catalog_cannot_silently_enter_optimizer(change):
    food = deepcopy(FOODS[0]); food.update(change)
    with pytest.raises(ValueError):
        validate_food(food)


def test_confidence_does_not_imply_medical_validation():
    food = deepcopy(FOODS[0]); food["source_record_id"] = "fixture-record"
    value = confidence(food)
    assert value["score"] == 90
    assert value["uncertainty"] == "UNKNOWN_NOT_QUANTIFIED"
    assert not value["checks"][-1]["passed"]


def test_catalog_snapshot_controls_recalculation_and_does_not_mutate_reference():
    catalog = deepcopy(FOODS)
    catalog[0]["carbs"] = 30
    result = calculate([Item(food_id=catalog[0]["id"], grams=150)], [], catalog)
    assert result["carbs"] == 45
    assert FOODS[0]["carbs"] != 30


def test_duplicate_catalog_ids_are_rejected():
    from fastapi import HTTPException
    with pytest.raises(HTTPException):
        checked_catalog([deepcopy(FOODS[0]), deepcopy(FOODS[0])])
