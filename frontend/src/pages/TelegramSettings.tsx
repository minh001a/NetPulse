import { useCallback, useEffect, useState } from "react";
import {
  deleteTelegramDestination,
  generateTelegramLinkCode,
  generateTelegramReplacementCode,
  getTelegramDestinations,
  sendTelegramTestNotification,
  setTelegramDestinationActive,
} from "../services/api";
import type {
  TelegramDestination,
  TelegramLinkCode,
} from "../types/telegram";
import "./TelegramSettings.css";

type LinkFlow = "add" | "replace";
type Notice = { type: "success" | "error"; message: string };
type ActiveLinkCode = TelegramLinkCode & {
  flow: LinkFlow;
  destinationId?: number;
};

function errorMessage(error: unknown, fallback: string): string {
  return error instanceof Error ? error.message : fallback;
}

function formatCountdown(seconds: number): string {
  const minutes = Math.floor(seconds / 60);
  const remainingSeconds = seconds % 60;
  return `${minutes}:${remainingSeconds.toString().padStart(2, "0")}`;
}

function TelegramSettings() {
  const [destinations, setDestinations] = useState<TelegramDestination[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [listError, setListError] = useState<string | null>(null);
  const [notice, setNotice] = useState<Notice | null>(null);
  const [activeCode, setActiveCode] = useState<ActiveLinkCode | null>(null);
  const [copyMessage, setCopyMessage] = useState<string | null>(null);
  const [busyAction, setBusyAction] = useState<string | null>(null);
  const [secondsRemaining, setSecondsRemaining] = useState(0);

  const loadDestinations = useCallback(async () => {
    try {
      const currentDestinations = await getTelegramDestinations();
      setDestinations(currentDestinations);
      setListError(null);
      return true;
    } catch (error) {
      setListError(
        errorMessage(error, "Unable to load Telegram destinations.")
      );
      return false;
    }
  }, []);

  useEffect(() => {
    let cancelled = false;
    getTelegramDestinations()
      .then((currentDestinations) => {
        if (cancelled) {
          return;
        }
        setDestinations(currentDestinations);
        setListError(null);
      })
      .catch((error: unknown) => {
        if (!cancelled) {
          setListError(
            errorMessage(error, "Unable to load Telegram destinations.")
          );
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, []);

  const codeExpired = activeCode !== null && secondsRemaining === 0;

  useEffect(() => {
    if (!activeCode || codeExpired) {
      return;
    }

    const timer = window.setInterval(() => {
      setSecondsRemaining((current) => Math.max(0, current - 1));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [activeCode, codeExpired]);

  useEffect(() => {
    if (!activeCode || codeExpired) {
      return;
    }

    const timer = window.setInterval(() => {
      void loadDestinations();
    }, 5000);
    return () => window.clearInterval(timer);
  }, [activeCode, codeExpired, loadDestinations]);

  async function refreshList() {
    setRefreshing(true);
    setNotice(null);
    const refreshed = await loadDestinations();
    if (refreshed) {
      setNotice({ type: "success", message: "Destination list refreshed." });
    }
    setRefreshing(false);
  }

  async function createLinkCode(flow: LinkFlow, destinationId?: number) {
    setBusyAction("link-code");
    setListError(null);
    setNotice(null);
    setCopyMessage(null);

    try {
      let generated: TelegramLinkCode;
      if (flow === "add") {
        generated = await generateTelegramLinkCode();
      } else if (destinationId !== undefined) {
        generated = await generateTelegramReplacementCode(destinationId);
      } else {
        throw new Error("Select a destination to replace.");
      }
      const expiresAtMs = new Date(generated.expiresAt).getTime();
      setActiveCode({
        ...generated,
        flow,
        destinationId,
      });
      setSecondsRemaining(
        Math.max(0, Math.ceil((expiresAtMs - Date.now()) / 1000))
      );
      setNotice({
        type: "success",
        message: flow === "add"
          ? "A new linking code is ready. No destination has been added yet."
          : "Replacement code created. The existing destination is unchanged until linking succeeds.",
      });
    } catch (error) {
      setNotice({
        type: "error",
        message: errorMessage(error, "Unable to create a linking code."),
      });
    } finally {
      setBusyAction(null);
    }
  }

  async function copyCode() {
    if (!activeCode || secondsRemaining === 0) {
      return;
    }

    try {
      await navigator.clipboard.writeText(activeCode.code);
      setCopyMessage("Code copied.");
    } catch {
      setCopyMessage("Copy was unavailable. Select and copy the code manually.");
    }
  }

  async function toggleDestination(destination: TelegramDestination) {
    const action = `destination-${destination.id}`;
    setBusyAction(action);
    setNotice(null);

    try {
      const updated = await setTelegramDestinationActive(
        destination.id,
        !destination.active
      );
      setDestinations((current) =>
        current.map((item) => item.id === updated.id ? updated : item)
      );
      setNotice({
        type: "success",
        message: `${updated.displayLabel} notifications ${updated.active ? "enabled" : "disabled"}.`,
      });
    } catch (error) {
      setNotice({
        type: "error",
        message: errorMessage(error, "Unable to update the destination."),
      });
    } finally {
      setBusyAction(null);
    }
  }

  async function removeDestination(destination: TelegramDestination) {
    const confirmed = window.confirm(
      `Remove ${destination.displayLabel}? Pending replacement codes for it will no longer work.`
    );
    if (!confirmed) {
      return;
    }

    setBusyAction(`destination-${destination.id}`);
    setNotice(null);
    try {
      await deleteTelegramDestination(destination.id);
      const refreshed = await loadDestinations();
      setNotice({
        type: refreshed ? "success" : "error",
        message: refreshed
          ? `${destination.displayLabel} was removed.`
          : `${destination.displayLabel} was removed, but the list could not be refreshed.`,
      });
    } catch (error) {
      setNotice({
        type: "error",
        message: errorMessage(error, "Unable to remove the destination."),
      });
    } finally {
      setBusyAction(null);
    }
  }

  async function testNotification() {
    setBusyAction("test-notification");
    setNotice(null);
    try {
      const result = await sendTelegramTestNotification();
      setNotice({
        type: result.failedCount === 0 ? "success" : "error",
        message: `${result.message} ${result.sentCount} sent, ${result.failedCount} failed.`,
      });
    } catch (error) {
      setNotice({
        type: "error",
        message: errorMessage(error, "Unable to send a test notification."),
      });
    } finally {
      setBusyAction(null);
    }
  }

  const activeDestinationCount = destinations.filter(
    (destination) => destination.active
  ).length;

  return (
    <main className="main-content telegram-settings-main">
      <header className="header telegram-settings-header">
        <div>
          <p className="header-breadcrumb">Settings / Notifications</p>
          <h1>Telegram Settings</h1>
        </div>
        <span className="telegram-header-note">
          {activeDestinationCount} active destination
          {activeDestinationCount === 1 ? "" : "s"}
        </span>
      </header>

      <section className="dashboard-content telegram-settings-content">
        <div className="telegram-settings-intro">
          <div>
            <h2>Notification destinations</h2>
            <p>
              Link private chats or groups to receive NetPulse status
              notifications.
            </p>
          </div>
          <div className="telegram-toolbar">
            <button
              className="telegram-button telegram-button-secondary"
              onClick={() => void refreshList()}
              disabled={loading || refreshing || busyAction !== null}
            >
              {refreshing ? "Refreshing…" : "Refresh"}
            </button>
            <button
              className="telegram-button telegram-button-primary"
              onClick={() => void createLinkCode("add")}
              disabled={loading || busyAction !== null}
            >
              {busyAction === "link-code" ? "Generating…" : "Add Telegram"}
            </button>
          </div>
        </div>

        {listError && (
          <div className="telegram-notice telegram-notice-error" role="alert">
            {listError}
          </div>
        )}
        {notice && (
          <div
            className={`telegram-notice telegram-notice-${notice.type}`}
            role={notice.type === "error" ? "alert" : "status"}
            aria-live="polite"
          >
            {notice.message}
          </div>
        )}

        <section className="telegram-panel" aria-labelledby="destinations-title">
          <div className="telegram-panel-heading">
            <div>
              <h3 id="destinations-title">Linked destinations</h3>
              <p>Chat identifiers are kept private and are never shown here.</p>
            </div>
            <button
              className="telegram-button telegram-button-secondary"
              onClick={() => void testNotification()}
              disabled={
                loading ||
                busyAction !== null ||
                activeDestinationCount === 0
              }
            >
              {busyAction === "test-notification"
                ? "Sending…"
                : "Test Notification"}
            </button>
          </div>

          {loading ? (
            <p className="telegram-empty-state" role="status">
              Loading Telegram destinations…
            </p>
          ) : destinations.length === 0 ? (
            <div className="telegram-empty-state">
              <h4>No Telegram destinations yet</h4>
              <p>
                Add a private chat or group to receive status-change
                notifications.
              </p>
            </div>
          ) : (
            <div className="telegram-destination-list">
              {destinations.map((destination) => {
                const rowBusy =
                  busyAction === `destination-${destination.id}`;
                return (
                  <article
                    className="telegram-destination-row"
                    key={destination.id}
                  >
                    <div className="telegram-destination-info">
                      <h4>{destination.displayLabel}</h4>
                      <span
                        className={`telegram-status ${destination.active ? "is-active" : "is-inactive"}`}
                      >
                        {destination.active ? "Active" : "Inactive"}
                      </span>
                    </div>

                    <div className="telegram-destination-actions">
                      <label className="telegram-toggle">
                        <input
                          type="checkbox"
                          role="switch"
                          checked={destination.active}
                          onChange={() => void toggleDestination(destination)}
                          disabled={loading || busyAction !== null}
                          aria-label={`Enable notifications for ${destination.displayLabel}`}
                        />
                        <span className="telegram-toggle-track" aria-hidden="true">
                          <span />
                        </span>
                      </label>
                      <button
                        className="telegram-button telegram-button-secondary"
                        onClick={() =>
                          void createLinkCode("replace", destination.id)
                        }
                        disabled={loading || busyAction !== null}
                      >
                        {rowBusy ? "Working…" : "Replace"}
                      </button>
                      <button
                        className="telegram-button telegram-button-danger"
                        onClick={() => void removeDestination(destination)}
                        disabled={loading || busyAction !== null}
                      >
                        Remove
                      </button>
                    </div>
                  </article>
                );
              })}
            </div>
          )}
        </section>

        {activeCode && (
          <section className="telegram-panel telegram-code-panel">
            <div className="telegram-panel-heading">
              <div>
                <h3>
                  {activeCode.flow === "add"
                    ? "Link a Telegram destination"
                    : `Replace ${destinations.find((item) => item.id === activeCode.destinationId)?.displayLabel ?? "destination"}`}
                </h3>
                <p>
                  {activeCode.flow === "replace"
                    ? "The current destination remains unchanged until the new chat links successfully."
                    : "Generating this code does not add a destination. It appears after Telegram confirms the link."}
                </p>
              </div>
            </div>

            <div className="telegram-code-display">
              <code>{activeCode.code}</code>
              <button
                className="telegram-button telegram-button-secondary"
                onClick={() => void copyCode()}
                disabled={codeExpired || busyAction !== null}
              >
                Copy code
              </button>
            </div>
            {copyMessage && (
              <p className="telegram-copy-feedback" role="status">
                {copyMessage}
              </p>
            )}

            <p className="telegram-code-expiry">
              {codeExpired
                ? "This code has expired."
                : `Expires at ${new Date(activeCode.expiresAt).toLocaleTimeString()} · ${formatCountdown(secondsRemaining)} remaining`}
            </p>

            {codeExpired ? (
              <button
                className="telegram-button telegram-button-primary"
                onClick={() =>
                  void createLinkCode(
                    activeCode.flow,
                    activeCode.destinationId
                  )
                }
                disabled={busyAction !== null}
              >
                Generate another code
              </button>
            ) : (
              <div className="telegram-link-instructions">
                <p>
                  <strong>Private chat:</strong> open the bot and send{" "}
                  <code>/start {activeCode.code}</code>.
                </p>
                <p>
                  <strong>Group:</strong> add the bot, then send{" "}
                  <code>/link@NetPulseMonitorBot {activeCode.code}</code> (or{" "}
                  <code>/link {activeCode.code}</code>).
                </p>
              </div>
            )}

            <p className="telegram-auto-refresh">
              The destination list refreshes automatically while this code is
              valid. Confirm the link from the bot’s reply in Telegram.
            </p>
          </section>
        )}
      </section>
    </main>
  );
}

export default TelegramSettings;
