package com.example.presupuestariov2.data.modelos;

// Modelo de un ítem del presupuesto (capa Modelo)
public class BudgetItem {
    private String descripcion;
    private double cantidad;
    private String unidadMedida;
    private double precioUnitario;

    public BudgetItem(String descripcion, double cantidad, String unidadMedida, double precioUnitario) {
        this.descripcion = descripcion;
        this.cantidad = cantidad;
        this.unidadMedida = unidadMedida;
        this.precioUnitario = precioUnitario;
    }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public double getCantidad() { return cantidad; }
    public void setCantidad(double cantidad) { this.cantidad = cantidad; }

    public String getUnidadMedida() { return unidadMedida; }
    public void setUnidadMedida(String unidadMedida) { this.unidadMedida = unidadMedida; }

    public double getPrecioUnitario() { return precioUnitario; }
    public void setPrecioUnitario(double precioUnitario) { this.precioUnitario = precioUnitario; }

    // Subtotal del ítem: cantidad por precio unitario
    public double getSubtotal() {
        return cantidad * precioUnitario;
    }
}