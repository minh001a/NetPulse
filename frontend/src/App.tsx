
import { BrowserRouter, Routes, Route } from "react-router-dom";
import Sidebar from "./components/layout/Sidebar";
import Dashboard from "./pages/Dashboard";
import EndpointDetail from "./pages/EndpointDetail";
import "./App.css";
import Endpoints from "./pages/Endpoints";
import TelegramSettings from "./pages/TelegramSettings";

function App() {
  return (
    <BrowserRouter>
      <div className="app-layout">
        <Sidebar />

        <Routes>
          <Route path="/" element={<Dashboard />} />
          <Route path="/endpoints/:id" element={<EndpointDetail />} />
          <Route path="/endpoints" element={<Endpoints />} />
          <Route path="/settings/telegram" element={<TelegramSettings />} />
        </Routes>
      </div>
    </BrowserRouter>
  );
}

export default App;
