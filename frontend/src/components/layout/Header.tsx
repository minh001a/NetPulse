
function Header() {
  return (
    <header className="header">
      <div>
        <p className="header-breadcrumb">Monitoring / Dashboard</p>
        <h1>Dashboard</h1>
      </div>

      <div className="header-right">
        <span className="header-status">
          <span className="status-dot"></span>
          System Online
        </span>
      </div>
    </header>
  );
}

export default Header;
