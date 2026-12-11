"""Deterministic meal optimizer. Food values are per 100 g edible portion.

Available carbohydrate is reference total carbohydrate minus dietary fiber.
The small teaching dataset is not a validated Vietnamese clinical food database.
"""
import json
import time
from pathlib import Path
from typing import Annotated

from fastapi import FastAPI, HTTPException
from ortools.sat.python import cp_model
from pydantic import BaseModel, Field, model_validator
from food_quality import confidence, validate_food

app = FastAPI(title="GlucoCare Nutrition Engine", version="1.0.0")
FOODS = json.loads(Path(__file__).with_name("foods.json").read_text(encoding="utf-8"))
for food in FOODS:
    validate_food(food)
    food["confidence"] = confidence(food)
BY_ID = {food["id"]: food for food in FOODS}
DISCLAIMER = "Dữ liệu thực phẩm tham khảo cho đồ án, chưa kiểm duyệt lâm sàng; carbohydrate khả dụng = carbohydrate tổng trừ chất xơ. Cần chuyên gia duyệt trước khi dùng thực tế."
SUPPORTED_ALLERGIES = {"soy", "milk", "egg", "fish", "shellfish", "peanut", "tree-nut", "wheat", "sesame"}


class Constraints(BaseModel):
    catalog: list[dict] | None = Field(default=None, min_length=4, max_length=200)
    carb_min: float = Field(ge=10, le=150)
    carb_max: float = Field(ge=10, le=150)
    kcal_min: float = Field(ge=100, le=1500)
    kcal_max: float = Field(ge=100, le=1500)
    allergies: list[str] = Field(default_factory=list, max_length=30)

    @model_validator(mode="after")
    def valid_ranges(self):
        if self.carb_min > self.carb_max or self.kcal_min > self.kcal_max:
            raise ValueError("Invalid target interval")
        return self


class Item(BaseModel):
    food_id: str
    grams: float = Field(gt=0, le=1000)


class Calculation(BaseModel):
    catalog: list[dict] | None = Field(default=None, min_length=1, max_length=200)
    items: Annotated[list[Item], Field(min_length=1, max_length=15)]
    allergies: list[str] = Field(default_factory=list, max_length=30)


def validate_allergies(allergies: list[str]) -> None:
    unknown = set(allergies) - SUPPORTED_ALLERGIES
    if unknown:
        raise HTTPException(422, "Chưa có quy tắc đáng tin cậy cho dị ứng: " + ", ".join(sorted(unknown)))


def checked_catalog(catalog: list[dict] | None) -> list[dict]:
    if catalog is None:
        return FOODS
    if len({food.get("id") for food in catalog}) != len(catalog):
        raise HTTPException(422, "Catalog có mã thực phẩm trùng")
    try:
        for food in catalog:
            validate_food(food)
            if set(food["allergens"]) - SUPPORTED_ALLERGIES:
                raise ValueError("Unknown allergen in catalog")
    except (ValueError, TypeError, KeyError) as exc:
        raise HTTPException(422, "Catalog chưa đủ dữ liệu hợp lệ") from exc
    return [{**food, "confidence": confidence(food)} for food in catalog]


def calculate(items: list[Item], allergies: list[str], catalog: list[dict] | None = None) -> dict:
    validate_allergies(allergies)
    by_id = {food["id"]: food for food in checked_catalog(catalog)}
    if len({item.food_id for item in items}) != len(items):
        raise HTTPException(422, "Thực phẩm bị lặp; hãy cộng số gram thành một dòng")
    totals = {key: 0.0 for key in ("carbs", "kcal", "protein", "fat", "fiber")}
    result = []
    for item in items:
        food = by_id.get(item.food_id)
        if not food or any(key not in food for key in totals):
            raise HTTPException(422, "Thiếu nguồn dữ liệu dinh dưỡng")
        if set(food["allergens"]) & set(allergies):
            raise HTTPException(422, "Thực phẩm vi phạm dị ứng")
        for key in totals:
            totals[key] += food[key] * item.grams / 100
        result.append({**food, "food_id": item.food_id, "grams": item.grams})
    return {**{key: round(value, 2) for key, value in totals.items()}, "items": result, "disclaimer": DISCLAIMER}


@app.get("/health")
def health():
    return {"status": "ok", "solver": "OR-Tools CP-SAT"}


@app.get("/foods")
def foods():
    return FOODS


@app.post("/calculate")
def calculate_route(request: Calculation):
    return calculate(request.items, request.allergies, request.catalog)


@app.post("/recommend")
def recommend(request: Constraints):
    validate_allergies(request.allergies)
    catalog = checked_catalog(request.catalog)
    by_id = {food["id"]: food for food in catalog}
    if "olive-oil" not in by_id or by_id["olive-oil"]["group"] != "fat":
        raise HTTPException(422, "Thiếu dữ liệu dầu ô liu dùng trong bộ tối ưu hiện tại")
    allowed = [food for food in catalog if not set(food["allergens"]) & set(request.allergies)]
    if set(by_id["olive-oil"]["allergens"]) & set(request.allergies):
        return {"plans": [], "message": "Thành phần dầu hiện tại không phù hợp dị ứng; cần chuyên gia rà soát."}
    # Search discrete 25 g servings; oil uses a separate 5 g unit.
    # Exactly one starch, protein and vegetable, plus olive oil.
    candidates = []
    started = time.monotonic()
    search_limited = False
    for starch in [f for f in allowed if f["group"] == "starch"]:
        for protein in [f for f in allowed if f["group"] == "protein"]:
            for vegetable in [f for f in allowed if f["group"] == "vegetable"]:
                if time.monotonic() - started >= 2:
                    search_limited = True
                    break
                selected = [starch, protein, vegetable, by_id["olive-oil"]]
                model = cp_model.CpModel()
                quantities = [model.new_int_var(3, 12, "starch"), model.new_int_var(3, 7, "protein"), model.new_int_var(4, 10, "vegetable"), model.new_int_var(1, 2, "oil")]
                units = [25, 25, 25, 5]
                # Scale to 1/10000 nutrient units to preserve decimal food values.
                def expression(key):
                    return sum(round(food[key] * unit * 100) * quantity for food, unit, quantity in zip(selected, units, quantities))
                carbs, kcal = expression("carbs"), expression("kcal")
                model.add(carbs >= round(request.carb_min * 10000))
                model.add(carbs <= round(request.carb_max * 10000))
                model.add(kcal >= round(request.kcal_min * 10000))
                model.add(kcal <= round(request.kcal_max * 10000))
                model.add(expression("protein") >= 200000)
                deviation = model.new_int_var(0, 1500000, "carb_deviation")
                model.add_abs_equality(deviation, carbs - round((request.carb_min + request.carb_max) * 5000))
                model.minimize(deviation)
                solver = cp_model.CpSolver()
                solver.parameters.max_time_in_seconds = min(0.5, max(0.001, 2 - (time.monotonic() - started)))
                solver.parameters.num_search_workers = 1
                solver.parameters.random_seed = 0
                status = solver.solve(model)
                if status not in (cp_model.OPTIMAL, cp_model.FEASIBLE):
                    continue
                result = calculate([Item(food_id=food["id"], grams=unit * solver.value(quantity)) for food, unit, quantity in zip(selected, units, quantities)], request.allergies, catalog)
                if not (request.carb_min <= result["carbs"] <= request.carb_max and request.kcal_min <= result["kcal"] <= request.kcal_max):
                    continue
                result["name"] = f"{starch['name']} · {protein['name']}"
                result["reason"] = "Đạt khoảng carbohydrate/năng lượng đã duyệt, protein ≥20g; đã loại dị ứng khai báo. Không tính GI tổng của bữa."
                result["score"] = round(abs(result["carbs"] - (request.carb_min + request.carb_max) / 2), 2)
                result["explanation"] = {"target_carbs": [request.carb_min, request.carb_max], "target_kcal": [request.kcal_min, request.kcal_max], "ranking": "ABSOLUTE_CARB_MIDPOINT_DEVIATION", "ranking_score": result["score"], "source_status": "REFERENCE_ONLY", "clinical_review": False}
                candidates.append(result)
            if search_limited:
                break
        if search_limited:
            break
    candidates.sort(key=lambda plan: (plan["score"], plan["name"]))
    message = DISCLAIMER if candidates else "Không tìm được khẩu phần trong phạm vi tìm kiếm. Cần chuyên gia rà soát mục tiêu hoặc bổ sung dữ liệu thực phẩm."
    if search_limited:
        message += " Đã đạt giới hạn thời gian tìm kiếm; chưa đánh giá toàn bộ tổ hợp."
    return {"plans": candidates[:3], "message": message, "search_limited": search_limited}
