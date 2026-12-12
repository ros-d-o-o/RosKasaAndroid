package si.ros.RosKasa.models;

import java.math.BigDecimal;

public class AkcijaArtikelTp {
    private int nivo4Id;
    private int izbira;
    private BigDecimal enotaProdaje;
    private BigDecimal kolicina;
    private BigDecimal cena;

    public AkcijaArtikelTp() {}

    public int getNivo4Id() {
        return nivo4Id;
    }

    public void setNivo4Id(int nivo4Id) {
        this.nivo4Id = nivo4Id;
    }

    public int getIzbira() {
        return izbira;
    }

    public void setIzbira(int izbira) {
        this.izbira = izbira;
    }

    public BigDecimal getEnotaProdaje() {
        return enotaProdaje;
    }

    public void setEnotaProdaje(BigDecimal enotaProdaje) {
        this.enotaProdaje = enotaProdaje;
    }

    public BigDecimal getKolicina() {
        return kolicina;
    }

    public void setKolicina(BigDecimal kolicina) {
        this.kolicina = kolicina;
    }

    public BigDecimal getCena() {
        return cena;
    }

    public void setCena(BigDecimal cena) {
        this.cena = cena;
    }
}
