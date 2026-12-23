
import { useEffect, useState, useCallback } from "react";
import { useParams } from "react-router-dom";
import Header from "../components/layout/Header";
import ResponseTimeChart from "../components/dashboard/ResponseTimeChart";
import {
  getEndpointById,
  getEndpointChecks,
} from "../services/api";
import type { Endpoint, EndpointCheck } from "../types/endpoint";

const REFRESH_INTERVAL = 10 * 60 * 1000;

function formatDate(dateString: string): string {
  return new Date(dateString).toLocaleString();
}

function EndpointDetail() {
  const { id } = useParams();

  const [endpoint, setEndpoint] = useState<Endpoint | null>(null);
  const [checks, setChecks] = useState<EndpointCheck[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadEndpointDetails = useCallback(async (showLoading = false) => {
    const endpointId = Number(id);

    if (!Number.isInteger(endpointId) || endpointId <= 0) {
      setError("Invalid endpoint ID.");
      setLoading(false);
      return;
    }

    try {
      if (showLoading) setLoading(true);

      const [endpointData, checkData] = await Promise.all([
        getEndpointById(endpointId),
        getEndpointChecks(endpointId),
      ]);

      if (!endpointData) {
        setError("Endpoint not found.");
        return;
      }

      const sortedChecks = [...checkData].sort(
        (a, b) =>
          new Date(b.checkedAt).getTime() -
          new Date(a.checkedAt).getTime()
      );

      setEndpoint(endpointData);
      setChecks(sortedChecks);
      setError(null);
    } catch (err) {
      console.error("Unable to load endpoint details:", err);
      setError("Unable to refresh endpoint details.");
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadEndpointDetails(true);

    const intervalId = window.setInterval(() => {
      loadEndpointDetails();
    }, REFRESH_INTERVAL);

    return () => {
      window.clearInterval(intervalId);
    };
  }, [loadEndpointDetails]);

  const latestCheck = checks[0] ?? null;
  const history = checks.slice(0, 10);

  const status = latestCheck?.status ?? "UNKNOWN";

  const statusClass =
    status === "UP"
      ? "status-up"
      : status === "DOWN"
        ? "status-down"
        : "status-unknown";

  return (
    <main className="main-content">
      <Header />

      <section className="dashboard-content">
        {loading && <p>Loading endpoint details...</p>}

        {error && <p className="error-message">{error}</p>}

        {endpoint && !loading && (
          <>
            <div className="welcome-section">
              <div>
                <h2>{endpoint.name}</h2>
                <p>{endpoint.url}</p>
              </div>

              <span className={statusClass}>{status}</span>
            </div>

            <section className="endpoint-overview">
              <div>
                <p className="summary-label">HTTP Status Code</p>
                <h3>{latestCheck?.httpStatusCode ?? "—"}</h3>
              </div>

              <div>
                <p className="summary-label">Response Time</p>
                <h3>
                  {latestCheck && latestCheck.responseTimeMs > 0
                    ? `${latestCheck.responseTimeMs} ms`
                    : "—"}
                </h3>
              </div>

              <div>
                <p className="summary-label">Last Checked</p>
                <h3>
                  {latestCheck
                    ? formatDate(latestCheck.checkedAt)
                    : "Never"}
                </h3>
              </div>
            </section>

            {latestCheck?.errorMessage && (
              <div className="endpoint-error">
                <p className="summary-label">Last Check Error</p>
                <p>{latestCheck.errorMessage}</p>
              </div>
            )}

            <ResponseTimeChart checks={history} />

            <section className="endpoint-history">
              <div className="section-heading">
                <h3>Health Check History</h3>
                <span>{history.length} records</span>
              </div>

              {history.length === 0 ? (
                <p className="empty-message">
                  No health check history available.
                </p>
              ) : (
                <div className="table-container">
                  <table className="endpoint-table">
                    <thead>
                      <tr>
                        <th>Status</th>
                        <th>HTTP Code</th>
                        <th>Response Time</th>
                        <th>Checked At</th>
                      </tr>
                    </thead>

                    <tbody>
                      {history.map((check) => {
                        const rowStatusClass =
                          check.status === "UP"
                            ? "status-up"
                            : check.status === "DOWN"
                              ? "status-down"
                              : "status-unknown";

                        return (
                          <tr key={check.id}>
                            <td>
                              <span className={rowStatusClass}>
                                {check.status}
                              </span>
                            </td>
                            <td>{check.httpStatusCode ?? "—"}</td>
                            <td>
                              {check.responseTimeMs > 0
                                ? `${check.responseTimeMs} ms`
                                : "—"}
                            </td>
                            <td>{formatDate(check.checkedAt)}</td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </section>
          </>
        )}
      </section>
    </main>
  );
}

export default EndpointDetail;
