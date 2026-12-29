package com.netpulse.netpulse_api.dto;

public class EndpointResponse {

    private Long id;
    private String name;
    private String url;
    private Integer checkIntervalMinutes;

    public EndpointResponse(
            Long id,
            String name,
            String url,
            Integer checkIntervalMinutes
    ) {
        this.id = id;
        this.name = name;
        this.url = url;
        this.checkIntervalMinutes = checkIntervalMinutes;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getUrl() {
        return url;
    }

    public Integer getCheckIntervalMinutes() {
        return checkIntervalMinutes;
    }
}