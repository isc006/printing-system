package ru.ithub.app;

import jakarta.persistence.*;

@Entity
@Table(name = "print_orders")
public class PrintOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long clientId;
    private String product;
    private String paper;
    private Integer copies;
    private Boolean ready;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getClientId() { return clientId; }
    public void setClientId(Long clientId) { this.clientId = clientId; }

    public String getProduct() { return product; }
    public void setProduct(String product) { this.product = product; }

    public String getPaper() { return paper; }
    public void setPaper(String paper) { this.paper = paper; }

    public Integer getCopies() { return copies; }
    public void setCopies(Integer copies) { this.copies = copies; }

    public Boolean getReady() { return ready; }
    public void setReady(Boolean ready) { this.ready = ready; }
}
