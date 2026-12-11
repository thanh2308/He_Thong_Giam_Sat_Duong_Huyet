package vn.glucocare;

import java.time.*;

final class AlertRules {
    record Result(String severity, String code, String message) {}
    @org.springframework.lang.Nullable
    static Result evaluate(double value, String context, String quality, boolean assistance, boolean symptoms, Instant measuredAt, double low, double high, double postHigh) {
        if (assistance) return new Result("CRITICAL", "ASSISTANCE_REQUIRED", "Cần người hỗ trợ: liên hệ cấp cứu 115 hoặc người chăm sóc ngay. Không cho ăn/uống nếu không tỉnh táo hoặc không nuốt an toàn.");
        if (!quality.equals("VALID")) return new Result("WARNING", "VERIFY_READING", "Dữ liệu chưa tin cậy. Đo kiểm tra bằng thiết bị phù hợp; nếu có triệu chứng hãy tìm hỗ trợ ngay.");
        boolean old = measuredAt.isBefore(Instant.now().minus(Duration.ofMinutes(30)));
        String prefix = old ? "Bản ghi trong quá khứ; cần kiểm tra tình trạng hiện tại. " : "";
        if (value < 54) return new Result("CRITICAL", "LOW_LEVEL_2", prefix + "Hạ glucose mức 2 (<54 mg/dL). Nếu tỉnh và nuốt được, dùng 15g carbohydrate hấp thu nhanh, kiểm tra lại sau 15 phút; tìm hỗ trợ y tế. Không dùng thực đơn gợi ý để xử trí.");
        if (value < 70) return new Result("WARNING", "LOW_LEVEL_1", prefix + "Hạ glucose mức 1 (<70 mg/dL). Nếu tỉnh và nuốt được, dùng 15g carbohydrate hấp thu nhanh, đo lại sau 15 phút và làm theo kế hoạch bác sĩ.");
        if (value >= 300 && symptoms) return new Result("CRITICAL", "HIGH_WITH_SYMPTOMS", prefix + "Glucose cao kèm triệu chứng: liên hệ cơ sở y tế ngay để đánh giá. Không tự điều chỉnh thuốc hoặc insulin.");
        double upper = context.equals("POST_MEAL") ? postHigh : high;
        if (value > upper) return new Result("WARNING", "ABOVE_TARGET", prefix + "Glucose vượt mục tiêu cá nhân. Theo dõi triệu chứng và thực hiện kế hoạch bác sĩ; một giá trị vượt 180 mg/dL không tự động là cấp cứu.");
        if (value < low) return new Result("INFO", "BELOW_TARGET", prefix + "Glucose dưới mục tiêu cá nhân. Theo dõi và đối chiếu kế hoạch bác sĩ.");
        return null;
    }
}
