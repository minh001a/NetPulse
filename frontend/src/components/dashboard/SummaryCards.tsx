
import type { DashboardSummary } from "../../types/endpoint";

interface SummaryCardsProps {
  summary: DashboardSummary;
}

function SummaryCards({ summary }: SummaryCardsProps) {
  const cards = [
    {
      label: "Total Endpoints",
      value: summary.totalEndpoints,
      color: "#111827",
    },
    {
      label: "UP",
      value: summary.upEndpoints,
      color: "#15803d",
    },
    {
      label: "DOWN",
      value: summary.downEndpoints,
      color: "#dc2626",
    },
    {
      label: "UNKNOWN",
      value: summary.unknownEndpoints,
      color: "#4b5563",
    },
  ];

  return (
    <div className="summary-grid">
      {cards.map((card) => (
        <div className="summary-card" key={card.label}>
          <p className="summary-label">{card.label}</p>

          <h3 style={{ color: card.color }}>
            {card.value}
          </h3>
        </div>
      ))}
    </div>
  );
}

export default SummaryCards;
