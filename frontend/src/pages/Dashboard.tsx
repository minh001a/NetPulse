
import { useCallback, useEffect, useState } from "react";
import Header from "../components/layout/Header";
import SummaryCards from "../components/dashboard/SummaryCards";
import EndpointTable from "../components/dashboard/EndpointTable";
import {
  getDashboardSummary,
  getEndpoints,
  runAllHealthChecks,
} from "../services/api";
import type {
  DashboardSummary,
  Endpoint,
} from "../types/endpoint";

function Dashboard() {
  const [summary, setSummary] = useState<DashboardSummary | null>(null);
  const [endpoints, setEndpoints] = useState<Endpoint[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [noticeType, setNoticeType] = useState<"success" | "error">("success");

  const loadDashboard = useCallback(async (isRefresh = false) => {
    if (isRefresh) {
      setRefreshing(true);
    } else {
      setLoading(true);
    }

    setError(null);
    setNotice(null);

    try {
      let checkedCount: number | null = null;

      // Run health checks before refreshing dashboard data.
      if (isRefresh) {
        const checkResult = await runAllHealthChecks();
        checkedCount = checkResult.checkedCount;
      }

      const [summaryData, endpointData] = await Promise.all([
        getDashboardSummary(),
        getEndpoints(),
      ]);

      setSummary(summaryData);
      setEndpoints(endpointData);

      if (isRefresh) {
        setNoticeType("success");
        setNotice(
          `Health checks completed for ${checkedCount} endpoints. Dashboard updated.`
        );
      }
    } catch (err) {
      console.error("Unable to load dashboard:", err);

      if (isRefresh) {
        setNoticeType("error");
        setNotice("Unable to refresh dashboard. Please try again.");
      } else {
        setError("Unable to load dashboard data.");
      }
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  return (
    <main className="main-content">
      <Header />

      <section className="dashboard-content">
        <div className="welcome-section">
          <div>
            <h2>System Overview</h2>
            <p>Monitor the health and performance of your endpoints.</p>
          </div>

          <button
            className="refresh-button"
            onClick={() => loadDashboard(true)}
            disabled={refreshing}
          >
            {refreshing ? "Checking endpoints..." : "↻ Refresh"}
          </button>
        </div>

        {notice && (
          <div className={`refresh-notice ${noticeType}`}>
            {notice}
          </div>
        )}

        {loading && <p>Loading dashboard...</p>}
        {error && <p className="error-message">{error}</p>}

        {summary && <SummaryCards summary={summary} />}
        {summary && <EndpointTable endpoints={endpoints} />}
      </section>
    </main>
  );
}

export default Dashboard;
