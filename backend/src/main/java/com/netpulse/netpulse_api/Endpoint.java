
package com.netpulse.netpulse_api;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.OneToMany;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Entity
public class Endpoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Endpoint name must not be blank")
    @Size(max = 100, message = "Endpoint name must not exceed 100 characters")
    @Column(nullable = false, length = 100)
    private String name;

    @NotBlank(message = "Endpoint URL must not be blank")
    @Size(max = 2048, message = "Endpoint URL must not exceed 2048 characters")
    @Pattern(
        regexp = "^https?://.+$",
        message = "Endpoint URL must start with http:// or https://"
    )
    @Column(nullable = false, length = 2048)
    private String url;

    @Min(value = 1, message = "Health check interval must be at least 1 minute")
    @Column(
        name = "check_interval_minutes",
        nullable = false,
        columnDefinition = "integer default 10"
    )
    private Integer checkIntervalMinutes = 10;

    // One endpoint can have multiple health check records.
    // The relationship is managed by the "endpoint" field in EndpointCheck.
    @OneToMany(mappedBy = "endpoint")
    private List<EndpointCheck> checks = new ArrayList<>();

    // JPA requires a no-argument constructor.
    protected Endpoint() {
    }

    public Endpoint(String name, String url) {
        this.name = name;
        this.url = url;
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

    public List<EndpointCheck> getChecks() {
        return checks;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public void setCheckIntervalMinutes(Integer checkIntervalMinutes) {
        this.checkIntervalMinutes = checkIntervalMinutes;
    }
}
