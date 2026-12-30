
import { NavLink } from "react-router-dom";

function Sidebar() {
  return (
    <aside className="sidebar">
      <div className="sidebar-brand">
        <div className="brand-icon">N</div>
        <span>NetPulse</span>
      </div>

      <div className="sidebar-section">
        <p className="sidebar-label">MONITORING</p>

        <nav>
          <NavLink
            to="/"
            end
            className={({ isActive }) =>
              `nav-item ${isActive ? "active" : ""}`
            }
          >
            <span>▦</span>
            Dashboard
          </NavLink>

          <NavLink
            to="/endpoints"
            className={({ isActive }) =>
              `nav-item ${isActive ? "active" : ""}`
            }
          >
            <span>◎</span>
            Endpoints
          </NavLink>

          <NavLink
            to="/checks"
            className={({ isActive }) =>
              `nav-item ${isActive ? "active" : ""}`
            }
          >
            <span>◷</span>
            Check History
          </NavLink>
        </nav>
      </div>

      <div className="sidebar-section">
        <p className="sidebar-label">SETTINGS</p>
        <nav>
          <NavLink
            to="/settings/telegram"
            className={({ isActive }) =>
              `nav-item ${isActive ? "active" : ""}`
            }
          >
            <span>✉</span>
            Telegram Settings
          </NavLink>
        </nav>
      </div>

      <div className="sidebar-footer">
        <span className="status-dot"></span>
        Monitoring service active
      </div>
    </aside>
  );
}

export default Sidebar;
