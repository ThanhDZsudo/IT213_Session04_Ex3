package btvn.it213_ss4_ex3.model;

import jakarta.persistence.*;

@Entity
public class IncidentReport {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String orderCode;
    private String licensePlate;
    private String incidentType;
    private String urgency;

    // Bắt buộc sinh Getters và Setters để Service gán dữ liệu
    public void setOrderCode(String orderCode) { this.orderCode = orderCode; }
    public void setLicensePlate(String licensePlate) { this.licensePlate = licensePlate; }
    public void setIncidentType(String incidentType) { this.incidentType = incidentType; }
    public void setUrgency(String urgency) { this.urgency = urgency; }
    public String getOrderCode() { return orderCode; }
}