
import {
  ResponsiveContainer,
  LineChart,
  Line,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  ReferenceLine,
  Dot,
} from "recharts";
import type { EndpointCheck } from "../../types/endpoint";

interface ResponseTimeChartProps {
  checks: EndpointCheck[];
}

function getResponseColor(value: number): string {
  if (value < 200) return "#16a34a";
  if (value <= 500) return "#eab308";
  return "#dc2626";
}

function ResponseTimeChart({ checks }: ResponseTimeChartProps) {
  const chartData = [...checks]
    .filter(
      (check) =>
        check.status === "UP" && check.responseTimeMs > 0
    )
    .reverse()
    .map((check) => ({
      time: new Date(check.checkedAt).toLocaleTimeString([], {
        hour: "2-digit",
        minute: "2-digit",
        second: "2-digit",
      }),
      responseTime: check.responseTimeMs,
    }));

  return (
    <section className="response-chart-section">
      <div className="section-heading">
        <h3>Response Time</h3>
        <span>Last 10 successful checks</span>
      </div>

      <div className="chart-legend">
        <span><i className="legend-dot fast" /> Fast (&lt; 200 ms)</span>
        <span><i className="legend-dot medium" /> Moderate (200–500 ms)</span>
        <span><i className="legend-dot slow" /> Slow (&gt; 500 ms)</span>
      </div>

      {chartData.length === 0 ? (
        <p className="empty-message">
          No successful response time data available.
        </p>
      ) : (
        <div className="response-chart">
          <ResponsiveContainer width="100%" height="100%">
            <LineChart
              data={chartData}
              margin={{ top: 15, right: 25, left: 10, bottom: 5 }}
            >
              <CartesianGrid
                strokeDasharray="3 3"
                stroke="#e5e7eb"
              />

              <XAxis
                dataKey="time"
                tick={{ fontSize: 12, fill: "#6b7280" }}
                stroke="#9ca3af"
              />

              <YAxis
                domain={[0, "auto"]}
                tick={{ fontSize: 12, fill: "#6b7280" }}
                stroke="#9ca3af"
                unit=" ms"
              />

              <Tooltip
                contentStyle={{
                  backgroundColor: "#ffffff",
                  border: "1px solid #e5e7eb",
                  borderRadius: "8px",
                  boxShadow: "0 4px 12px rgba(0,0,0,0.08)",
                }}
                formatter={(value) => [
                  `${value} ms`,
                  "Response Time",
                ]}
              />

              <ReferenceLine
                y={200}
                stroke="#eab308"
                strokeDasharray="5 5"
              />

              <ReferenceLine
                y={500}
                stroke="#dc2626"
                strokeDasharray="5 5"
              />

              <Line
                type="monotone"
                dataKey="responseTime"
                stroke="#64748b"
                strokeWidth={2}
                dot={(props) => {
                  const { cx, cy, payload } = props;

                  return (
                    <Dot
                      key={`dot-${payload.time}`}
                      cx={cx}
                      cy={cy}
                      r={5}
                      fill={getResponseColor(payload.responseTime)}
                      stroke="#ffffff"
                      strokeWidth={2}
                    />
                  );
                }}
                activeDot={{ r: 7 }}
              />
            </LineChart>
          </ResponsiveContainer>
        </div>
      )}
    </section>
  );
}

export default ResponseTimeChart;
