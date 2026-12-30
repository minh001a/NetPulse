
import type {
  DashboardSummary,
  Endpoint,
  EndpointCheck,
} from "../types/endpoint";
import type {
  TelegramDestination,
  TelegramLinkCode,
  TelegramTestNotificationResult,
} from "../types/telegram";

// Use the same origin; Nginx or Vite proxy forwards requests to the backend.
const API_BASE_URL = "/api";

// Fetch dashboard summary from backend.
export async function getDashboardSummary(): Promise<DashboardSummary> {
  const response = await fetch(`${API_BASE_URL}/dashboard/summary`);

  if (!response.ok) {
    throw new Error("Failed to fetch dashboard summary");
  }

  return response.json();
}

// Fetch all endpoints from the backend.
export async function getEndpoints(): Promise<Endpoint[]> {
  const response = await fetch(`${API_BASE_URL}/endpoints`);

  if (!response.ok) {
    throw new Error("Failed to fetch endpoints");
  }

  return response.json();
}

// Fetch a single endpoint by ID.
export async function getEndpointById(
  endpointId: number
): Promise<Endpoint | null> {
  const endpoints = await getEndpoints();

  return (
    endpoints.find((endpoint) => endpoint.id === endpointId) ?? null
  );
}

// Fetch the latest health check of an endpoint.
export async function getLatestEndpointCheck(
  endpointId: number
): Promise<EndpointCheck | null> {
  const response = await fetch(
    `${API_BASE_URL}/endpoints/${endpointId}/checks/latest`
  );

  // No health check history for this endpoint.
  if (response.status === 404) {
    return null;
  }

  if (!response.ok) {
    throw new Error(
      `Failed to fetch latest check for endpoint ${endpointId}`
    );
  }

  return response.json();
}




// Fetch health check history of an endpoint.
export async function getEndpointChecks(
  endpointId: number
): Promise<EndpointCheck[]> {
  const response = await fetch(
    `${API_BASE_URL}/endpoints/${endpointId}/checks`
  );

  if (!response.ok) {
    throw new Error(
      `Failed to fetch check history for endpoint ${endpointId}`
    );
  }

  return response.json();
}



export async function runAllHealthChecks(): Promise<{
  message: string;
  checkedCount: number;
}> {
  const response = await fetch(`${API_BASE_URL}/endpoints/check-all`, {
    method: "POST",
  });

  if (!response.ok) {
    throw new Error("Unable to run health checks");
  }

  return response.json();
}



// Create a new endpoint.
export async function createEndpoint(data: {
  name: string;
  url: string;
  checkIntervalMinutes: number;
}): Promise<Endpoint> {
  const response = await fetch(`${API_BASE_URL}/endpoints`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    body: JSON.stringify(data),
  });

  if (!response.ok) {
    throw new Error("Failed to create endpoint");
  }

  return response.json();
}

// Update an existing endpoint.
export async function updateEndpoint(
  endpointId: number,
  data: {
    name: string;
    url: string;
    checkIntervalMinutes: number;
  }
): Promise<Endpoint> {
  const response = await fetch(
    `${API_BASE_URL}/endpoints/${endpointId}`,
    {
      method: "PUT",
      headers: {
        "Content-Type": "application/json",
      },
      body: JSON.stringify(data),
    }
  );

  if (!response.ok) {
    throw new Error("Failed to update endpoint");
  }

  return response.json();
}

// Delete an endpoint.
export async function deleteEndpoint(
  endpointId: number
): Promise<void> {
  const response = await fetch(
    `${API_BASE_URL}/endpoints/${endpointId}`,
    {
      method: "DELETE",
    }
  );

  if (!response.ok) {
    throw new Error("Failed to delete endpoint");
  }
}

function telegramRequestError(
  status: number,
  fallbackMessage: string
): Error {
  if (status === 400) {
    return new Error("The Telegram request was invalid. Please try again.");
  }
  if (status === 404) {
    return new Error("That Telegram destination no longer exists.");
  }
  if (status === 409) {
    return new Error("Add an active Telegram destination before testing.");
  }
  if (status === 502) {
    return new Error(
      "Telegram could not deliver the test message to every active destination."
    );
  }
  return new Error(fallbackMessage);
}

export async function getTelegramDestinations(): Promise<
  TelegramDestination[]
> {
  const response = await fetch(`${API_BASE_URL}/telegram/destinations`);
  if (!response.ok) {
    throw telegramRequestError(
      response.status,
      "Unable to load Telegram destinations."
    );
  }
  return response.json();
}

export async function generateTelegramLinkCode(): Promise<TelegramLinkCode> {
  const response = await fetch(`${API_BASE_URL}/telegram/destinations/link`, {
    method: "POST",
  });
  if (!response.ok) {
    throw telegramRequestError(response.status, "Unable to create a link code.");
  }
  return response.json();
}

export async function generateTelegramReplacementCode(
  destinationId: number
): Promise<TelegramLinkCode> {
  const response = await fetch(
    `${API_BASE_URL}/telegram/destinations/${destinationId}/replace`,
    { method: "POST" }
  );
  if (!response.ok) {
    throw telegramRequestError(
      response.status,
      "Unable to create a replacement code."
    );
  }
  return response.json();
}

export async function setTelegramDestinationActive(
  destinationId: number,
  active: boolean
): Promise<TelegramDestination> {
  const response = await fetch(
    `${API_BASE_URL}/telegram/destinations/${destinationId}/active`,
    {
      method: "PATCH",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ active }),
    }
  );
  if (!response.ok) {
    throw telegramRequestError(
      response.status,
      "Unable to update the Telegram destination."
    );
  }
  return response.json();
}

export async function deleteTelegramDestination(
  destinationId: number
): Promise<void> {
  const response = await fetch(
    `${API_BASE_URL}/telegram/destinations/${destinationId}`,
    { method: "DELETE" }
  );
  if (!response.ok) {
    throw telegramRequestError(
      response.status,
      "Unable to remove the Telegram destination."
    );
  }
}

export async function sendTelegramTestNotification(): Promise<TelegramTestNotificationResult> {
  const response = await fetch(
    `${API_BASE_URL}/telegram/destinations/test-notification`,
    { method: "POST" }
  );
  if (response.status === 502) {
    return response.json();
  }
  if (!response.ok) {
    throw telegramRequestError(
      response.status,
      "Unable to send a Telegram test notification."
    );
  }
  return response.json();
}
