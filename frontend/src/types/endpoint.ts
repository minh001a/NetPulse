
export interface DashboardSummary {
  totalEndpoints: number;
  upEndpoints: number;
  downEndpoints: number;
  unknownEndpoints: number;
}


export interface Endpoint {
  id: number;
  name: string;
  url: string;
  checkIntervalMinutes: number;
}



export interface EndpointCheck {
  id: number;
  endpointId: number;
  status: "UP" | "DOWN" | "UNKNOWN";
  httpStatusCode: number | null;
  responseTimeMs: number;
  errorMessage: string | null;
  checkedAt: string;
}
