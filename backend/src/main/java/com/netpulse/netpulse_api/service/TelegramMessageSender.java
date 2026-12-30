package com.netpulse.netpulse_api.service;

public interface TelegramMessageSender {

    void sendMessage(String chatId, String message);
}
