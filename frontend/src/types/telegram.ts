export interface TelegramDestination {
  id: number;
  displayLabel: string;
  active: boolean;
}

export interface TelegramLinkCode {
  code: string;
  expiresAt: string;
}

export interface TelegramTestNotificationResult {
  message: string;
  sentCount: number;
  failedCount: number;
}
