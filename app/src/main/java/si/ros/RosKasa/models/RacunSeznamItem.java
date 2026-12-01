package si.ros.RosKasa.models;

import java.math.BigDecimal;
import java.util.Locale;

public class RacunSeznamItem {
    private int racunId;
    private Integer kasiral;
    private String marker;
    private Integer status;
    private Integer stornoRacunId;
    private Integer stornoOriginal;
    private BigDecimal znesek;
    private BigDecimal placano;
    private Boolean isLocked;
    private boolean placanoPresentInSoap = false;

    public RacunSeznamItem() {
    }

    public RacunSeznamItem(int racunId, Integer kasiral, String marker, Integer status, Integer stornoRacunId, BigDecimal znesek) {
        this(racunId, kasiral, marker, status, stornoRacunId, znesek, null);
    }

    public RacunSeznamItem(int racunId, Integer kasiral, String marker, Integer status,
                           Integer stornoRacunId, BigDecimal znesek, BigDecimal placano) {
        this.racunId = racunId;
        this.kasiral = kasiral;
        this.marker = marker;
        this.status = status;
        this.stornoRacunId = stornoRacunId;
        this.znesek = znesek;
        this.placano = placano;
    }

    public int getRacunId() {
        return racunId;
    }

    public void setRacunId(int racunId) {
        this.racunId = racunId;
    }

    public Integer getKasiral() {
        return kasiral;
    }

    public void setKasiral(Integer kasiral) {
        this.kasiral = kasiral;
    }

    public String getMarker() {
        return marker;
    }

    public void setMarker(String marker) {
        this.marker = marker;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Integer getStornoRacunId() {
        return stornoRacunId;
    }

    public void setStornoRacunId(Integer stornoRacunId) {
        this.stornoRacunId = stornoRacunId;
    }

    public Integer getStornoOriginal() {
        return stornoOriginal;
    }

    public void setStornoOriginal(Integer stornoOriginal) {
        this.stornoOriginal = stornoOriginal;
    }

    public BigDecimal getZnesek() {
        return znesek;
    }

    public void setZnesek(BigDecimal znesek) {
        this.znesek = znesek;
    }

    public BigDecimal getPlacano() {
        return placano;
    }

    public void setPlacano(BigDecimal placano) {
        this.placano = placano;
    }

    public Boolean getIsLocked() {
        return isLocked;
    }

    public void setIsLocked(Boolean isLocked) {
        this.isLocked = isLocked;
    }

    public boolean isPlacanoPresentInSoap() {
        return placanoPresentInSoap;
    }

    public void setPlacanoPresentInSoap(boolean placanoPresentInSoap) {
        this.placanoPresentInSoap = placanoPresentInSoap;
    }

    public boolean isPlacan() {
        if (placano != null && placano.compareTo(BigDecimal.ZERO) != 0) {
            if (znesek != null && znesek.compareTo(BigDecimal.ZERO) > 0) {
                return placano.compareTo(znesek) >= 0;
            } else if (znesek != null && znesek.compareTo(BigDecimal.ZERO) < 0) {
                return placano.compareTo(znesek) <= 0;
            }
            return placano.compareTo(BigDecimal.ZERO) > 0;
        }
        return Boolean.TRUE.equals(isLocked) && !placanoPresentInSoap;
    }

    public boolean hasAnyPayment() {
        if (Boolean.TRUE.equals(isLocked)) return true;
        return placano != null && placano.compareTo(BigDecimal.ZERO) != 0;
    }

    public boolean isDelnoPlacan() {
        return hasAnyPayment() && !isPlacan();
    }

    public BigDecimal getPreostanekZaPlacilo() {
        BigDecimal zn = znesek != null ? znesek : BigDecimal.ZERO;
        BigDecimal pl = placano != null ? placano : BigDecimal.ZERO;
        BigDecimal diff = zn.subtract(pl);
        if (zn.compareTo(BigDecimal.ZERO) > 0 && diff.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO;
        }
        if (zn.compareTo(BigDecimal.ZERO) < 0 && diff.compareTo(BigDecimal.ZERO) > 0) {
            return BigDecimal.ZERO;
        }
        return diff;
    }

    public String getFormattedZnesek() {
        if (znesek != null) {
            return String.format(Locale.getDefault(), "%.2f €", znesek);
        }
        return String.format(Locale.getDefault(), "%.2f €", BigDecimal.ZERO);
    }

    public String getFormattedPlacano() {
        if (placano != null) {
            return String.format(Locale.getDefault(), "%.2f €", placano);
        }
        return String.format(Locale.getDefault(), "%.2f €", BigDecimal.ZERO);
    }

    public String getStatusDescription() {
        if (status == null) return "Neznano";
        switch (status) {
            case 1: return "Odprt";
            case 2: return "Izpisan";
            case 4: return "Obračunan";
            default: return "Status " + status;
        }
    }
}
