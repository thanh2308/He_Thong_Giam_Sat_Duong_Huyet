"""Documentation completeness index, never a probability or clinical validation."""
from urllib.parse import urlparse
import math

NUTRIENTS = ("carbs", "kcal", "protein", "fat", "fiber")


def validate_food(food: dict) -> None:
    if not food.get("id") or not food.get("name"):
        raise ValueError("Food id/name missing")
    if food.get("basis_grams") != 100:
        raise ValueError("Only per-100g edible portion is supported")
    if food.get("carbohydrate_definition") != "AVAILABLE_TOTAL_MINUS_FIBER":
        raise ValueError("Carbohydrate definition must be explicit")
    if any(type(food.get(n)) not in (int, float) or not math.isfinite(food[n]) or food[n] < 0 for n in NUTRIENTS):
        raise ValueError("Missing/invalid nutrient value")
    if not isinstance(food.get("allergens"), list) or food.get("group") not in {"starch", "protein", "vegetable", "fat"}:
        raise ValueError("Missing allergy/group metadata")
    if food["kcal"] > 1000 or any(food[n] > 100 for n in ("carbs", "protein", "fat", "fiber")):
        raise ValueError("Nutrient mass exceeds the 100g basis")
    if urlparse(food.get("source_url", "")).scheme != "https" or not urlparse(food.get("source_url", "")).hostname:
        raise ValueError("An HTTPS source URL is required")


def confidence(food: dict) -> dict:
    checks = [
        ("source_title_and_https", 25, bool(food.get("source")) and urlparse(food.get("source_url", "")).scheme == "https"),
        ("basis_and_carb_definition", 25, food.get("basis_grams") == 100 and food.get("carbohydrate_definition") == "AVAILABLE_TOTAL_MINUS_FIBER"),
        ("preparation_and_allergens", 20, bool(food.get("preparation")) and isinstance(food.get("allergens"), list)),
        ("traceable_source_record", 20, bool(food.get("source_record_id"))),
        ("documented_review", 10, bool(food.get("reviewed_by")) and bool(food.get("reviewed_at"))),
    ]
    return {"score": sum(weight for _, weight, passed in checks if passed), "scale": 100,
            "meaning": "DOCUMENTATION_COMPLETENESS_NOT_CLINICAL_PROBABILITY",
            "checks": [{"criterion": key, "weight": weight, "passed": passed} for key, weight, passed in checks],
            "uncertainty": "UNKNOWN_NOT_QUANTIFIED", "rubric_version": 1}
