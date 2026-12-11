import { Text, View } from "react-native";
import Svg, {
  Circle,
  Line,
  Polyline,
  Rect,
  Text as SvgText
} from "react-native-svg";
import type { Profile, Reading } from "../shared/client";

export default function GlucoseChart({
  readings,
  target
}: {
  readings: Reading[];
  target: Profile["target"];
}) {
  const points = readings
    .filter((r) => r.quality === "VALID")
    .slice(0, 20)
    .reverse();
  if (!points.length)
    return (
      <Text style={{ color: "#819589", margin: 15 }}>
        Chưa có dữ liệu hợp lệ cho biểu đồ.
      </Text>
    );
  const max = Math.max(220, ...points.map((r) => r.value_mgdl + 20));
  const from = Date.parse(points[0].measured_at),
    span = Math.max(
      1,
      Date.parse(points[points.length - 1].measured_at) - from
    );
  const x = (r: Reading) =>
    points.length === 1
      ? 180
      : 38 + ((Date.parse(r.measured_at) - from) / span) * 290;
  const y = (value: number) => 175 - (value / max) * 150;
  const label = (r: Reading) =>
    new Date(r.measured_at).toLocaleTimeString("vi-VN", {
      hour: "2-digit",
      minute: "2-digit"
    });
  return (
    <View
      accessibilityLabel="Biểu đồ glucose theo thời gian, mg/dL"
      style={{
        marginTop: 20,
        padding: 15,
        backgroundColor: "#fff",
        borderRadius: 14
      }}
    >
      <Text style={{ fontWeight: "700", color: "#315c4d", marginBottom: 14 }}>
        Diễn biến glucose · mg/dL
      </Text>
      <Svg viewBox="0 0 350 205" width="100%" height={205}>
        <Rect
          x={38}
          y={y(target.postmeal_high)}
          width={290}
          height={y(target.fasting_low) - y(target.postmeal_high)}
          fill="#e6f3e9"
        />
        {[50, 100, 150, 200, 300, 400, 500, 600]
          .filter((n) => n < max)
          .map((n) => (
            <ReactGroup key={n} value={n} y={y(n)} />
          ))}
        <Polyline
          points={points.map((r) => `${x(r)},${y(r.value_mgdl)}`).join(" ")}
          stroke="#0b786b"
          strokeWidth={2}
          fill="none"
        />
        {points.map((r) => (
          <Circle
            key={r.id}
            cx={x(r)}
            cy={y(r.value_mgdl)}
            r={3}
            fill={r.value_mgdl < 70 ? "#bf4942" : "#0b786b"}
          />
        ))}
        <SvgText x={38} y={198} fill="#819589" fontSize={10}>
          {label(points[0])}
        </SvgText>
        <SvgText x={328} y={198} textAnchor="end" fill="#819589" fontSize={10}>
          {label(points[points.length - 1])}
        </SvgText>
      </Svg>
      <Text style={{ fontSize: 10, color: "#819589", lineHeight: 17 }}>
        20 lần đo hợp lệ gần nhất. Vùng tô chỉ tham khảo; đánh giá theo bối cảnh
        từng lần đo.
      </Text>
    </View>
  );
}
function ReactGroup({ value, y }: { value: number; y: number }) {
  return (
    <>
      <Line
        x1={38}
        x2={328}
        y1={y}
        y2={y}
        stroke="#e0e9e2"
        strokeDasharray="3 4"
      />
      <SvgText x={28} y={y + 4} textAnchor="end" fill="#819589" fontSize={10}>
        {value}
      </SvgText>
    </>
  );
}
