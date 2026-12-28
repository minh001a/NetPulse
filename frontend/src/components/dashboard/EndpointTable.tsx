
import { useEffect, useMemo, useState } from "react";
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
  const [search, setSearch] = useState("");
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(10);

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

  const filteredEndpoints = useMemo(() => {
    const query = search.trim().toLocaleLowerCase();

    return endpoints.filter((endpoint) => {
      const matchesSearch =
        query.length === 0 ||
        endpoint.name.toLocaleLowerCase().includes(query) ||
        endpoint.url.toLocaleLowerCase().includes(query);
      const matchesStatus =
        statusFilter === "ALL" ||
        (checks[endpoint.id]?.status ?? "UNKNOWN") === statusFilter;

      return matchesSearch && matchesStatus;
    });
  }, [checks, endpoints, search, statusFilter]);

  const pageCount = Math.ceil(filteredEndpoints.length / pageSize);
  const currentPage = Math.min(page, Math.max(pageCount, 1));
  const pageEndpoints = filteredEndpoints.slice(
    (currentPage - 1) * pageSize,
    currentPage * pageSize
  );
  const firstResult =
    filteredEndpoints.length === 0 ? 0 : (currentPage - 1) * pageSize + 1;
  const lastResult = Math.min(currentPage * pageSize, filteredEndpoints.length);

  return (
    <section className="endpoint-section">
      <div className="section-heading">
        <h3>Monitored Endpoints</h3>
        <span>
          {filteredEndpoints.length} of {endpoints.length} endpoints
        </span>
      </div>

      <div className="endpoint-table-controls">
        <label className="endpoint-search">
          <span>Search endpoints</span>
          <input
            type="search"
            placeholder="Search by name or URL"
            value={search}
            onChange={(event) => {
              setSearch(event.target.value);
              setPage(1);
            }}
          />
        </label>

        <label className="endpoint-filter">
          <span>Filter by status</span>
          <select
            value={statusFilter}
            onChange={(event) => {
              setStatusFilter(event.target.value);
              setPage(1);
            }}
          >
            <option value="ALL">All statuses</option>
            <option value="UP">Up</option>
            <option value="DOWN">Down</option>
            <option value="UNKNOWN">Unknown</option>
          </select>
        </label>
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
            {pageEndpoints.length === 0 ? (
              <tr>
                <td colSpan={6} className="endpoint-empty-state">
                  {endpoints.length === 0
                    ? "No endpoints found."
                    : "No endpoints match your search or filter."}
                </td>
              </tr>
            ) : pageEndpoints.map((endpoint) => {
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

      <div className="endpoint-pagination">
        <span className="endpoint-result-count" aria-live="polite">
          Showing {firstResult}–{lastResult} of {filteredEndpoints.length}{" "}
          results
        </span>

        <div className="endpoint-pagination-actions">
          <label>
            <span>Rows per page</span>
            <select
              value={pageSize}
              onChange={(event) => {
                setPageSize(Number(event.target.value));
                setPage(1);
              }}
            >
              <option value={10}>10</option>
              <option value={25}>25</option>
              <option value={50}>50</option>
            </select>
          </label>

          <button
            className="endpoint-page-button"
            type="button"
            onClick={() => setPage(currentPage - 1)}
            disabled={currentPage <= 1}
          >
            Previous
          </button>
          <span aria-live="polite">
            Page {currentPage} of {Math.max(pageCount, 1)}
          </span>
          <button
            className="endpoint-page-button"
            type="button"
            onClick={() => setPage(currentPage + 1)}
            disabled={currentPage >= pageCount}
          >
            Next
          </button>
        </div>
      </div>
    </section>
  );
}

export default EndpointTable;
