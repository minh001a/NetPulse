
import { useEffect, useState } from "react";
import type { Endpoint, EndpointCheck } from "../../types/endpoint";
import { getLatestEndpointCheck } from "../../services/api";

interface EndpointTableProps {
  endpoints: Endpoint[];
}

function formatTimeAgo(dateString: string): string {
  // Treat timestamps without timezone information as UTC.
  // Backend containers currently generate timestamps using UTC.
  const hasTimezone = /(?:Z|[+-]\d{2}:\d{2})$/i.test(dateString);
  const normalizedDate = hasTimezone ? dateString : `${dateString}Z`;

  const checkedAt = new Date(normalizedDate).getTime();

  // Return a fallback if the timestamp is invalid.
  if (Number.isNaN(checkedAt)) return "Unknown";

  const diffSeconds = Math.floor((Date.now() - checkedAt) / 1000);

  // Handle timestamps that are slightly ahead of the current time.
  if (diffSeconds <= 0) return "Just now";

  if (diffSeconds < 60) return "Just now";

  const minutes = Math.floor(diffSeconds / 60);
  if (minutes < 60) {
    return `${minutes} ${minutes === 1 ? "minute" : "minutes"} ago`;
  }

  const hours = Math.floor(minutes / 60);
  if (hours < 24) {
    return `${hours} ${hours === 1 ? "hour" : "hours"} ago`;
  }

  const days = Math.floor(hours / 24);
  return `${days} ${days === 1 ? "day" : "days"} ago`;
}

function EndpointTable({ endpoints }: EndpointTableProps) {
  const [checks, setChecks] = useState<
    Record<number, EndpointCheck | null>
  >({});
  const [loading, setLoading] = useState(true);

  // Fetch the latest health check for every endpoint.
  useEffect(() => {
    let cancelled = false;

    async function loadChecks() {
      setLoading(true);

      const results = await Promise.all(
        endpoints.map(async (endpoint) => {
          try {
            const check = await getLatestEndpointCheck(endpoint.id);
            return [endpoint.id, check] as const;
          } catch (error) {
            console.error(
              `Unable to load check for endpoint ${endpoint.id}:`,
              error
            );
            return [endpoint.id, null] as const;
          }
        })
      );

      if (!cancelled) {
        setChecks(Object.fromEntries(results));
        setLoading(false);
      }
    }

    if (endpoints.length > 0) {
      loadChecks();
    } else {
      setChecks({});
      setLoading(false);
    }

    return () => {
      cancelled = true;
    };
  }, [endpoints]);

  return (
    <section className="endpoint-section">
      <div className="section-heading">
        <h3>Monitored Endpoints</h3>
        <span>{endpoints.length} endpoints</span>
      </div>

      <div className="table-container">
        <table className="endpoint-table">
          <thead>
            <tr>
              <th>Name</th>
              <th>URL</th>
              <th>Status</th>
              <th>HTTP Code</th>
              <th>Response Time</th>
              <th>Last Checked</th>
            </tr>
          </thead>

          <tbody>
            {endpoints.map((endpoint) => {
              const check = checks[endpoint.id];
              const status = loading
                ? "LOADING"
                : check?.status ?? "UNKNOWN";

              const statusClass =
                status === "UP"
                  ? "status-up"
                  : status === "DOWN"
                    ? "status-down"
                    : "status-unknown";

              return (
                <tr key={endpoint.id}>
                  <td>{endpoint.name}</td>
                  <td>{endpoint.url}</td>

                  <td>
                    <span className={statusClass}>
                      {status}
                    </span>
                  </td>

                  <td>{check?.httpStatusCode ?? "—"}</td>

                  <td>
                    {check && check.responseTimeMs > 0
                      ? `${check.responseTimeMs} ms`
                      : "—"}
                  </td>

                  <td>
                    {check?.checkedAt
                      ? formatTimeAgo(check.checkedAt)
                      : "—"}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </section>
  );
}

export default EndpointTable;
