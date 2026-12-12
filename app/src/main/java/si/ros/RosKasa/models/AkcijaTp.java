package si.ros.RosKasa.models;

import java.math.BigDecimal;

public class AkcijaTp {
    private int akcijaId;
    private Integer tipAkcije;
    private Integer placiloId;
    private Integer partnerIdZaPlacilo;
    private BigDecimal popustProc;
    private BigDecimal popustZnesek;
    private BigDecimal minVrednostRacuna;
    private String kuponId = "";
    private String naziv = "";
    private String tipNaziv = "";
    private String opis = "";
    private String tisk = "";
    private String datumOd = "";
    private String datumDo = "";

    public AkcijaTp() {}

    public int getAkcijaId() {
        return akcijaId;
    }

    public void setAkcijaId(int akcijaId) {
        this.akcijaId = akcijaId;
    }

    public Integer getTipAkcije() {
        return tipAkcije;
    }

    public int getTipAkcijeInt() {
        return tipAkcije != null ? tipAkcije : 0;
    }

    public void setTipAkcije(Integer tipAkcije) {
        this.tipAkcije = tipAkcije;
    }

    public Integer getPlaciloId() {
        return placiloId;
    }

    public int getPlaciloIdInt() {
        return placiloId != null ? placiloId : 0;
    }

    public void setPlaciloId(Integer placiloId) {
        this.placiloId = placiloId;
    }

    public Integer getPartnerIdZaPlacilo() {
        return partnerIdZaPlacilo;
    }

    public int getPartnerIdZaPlaciloInt() {
        return partnerIdZaPlacilo != null ? partnerIdZaPlacilo : 0;
    }

    public void setPartnerIdZaPlacilo(Integer partnerIdZaPlacilo) {
        this.partnerIdZaPlacilo = partnerIdZaPlacilo;
    }

    public BigDecimal getPopustProc() {
        return popustProc;
    }

    public void setPopustProc(BigDecimal popustProc) {
        this.popustProc = popustProc;
    }

    public BigDecimal getPopustZnesek() {
        return popustZnesek;
    }

    public void setPopustZnesek(BigDecimal popustZnesek) {
        this.popustZnesek = popustZnesek;
    }

    public BigDecimal getMinVrednostRacuna() {
        return minVrednostRacuna;
    }

    public void setMinVrednostRacuna(BigDecimal minVrednostRacuna) {
        this.minVrednostRacuna = minVrednostRacuna;
    }

    public String getKuponId() {
        return kuponId != null ? kuponId : "";
    }

    public void setKuponId(String kuponId) {
        this.kuponId = kuponId != null ? kuponId : "";
    }

    public String getNaziv() {
        return naziv != null ? naziv : "";
    }

    public void setNaziv(String naziv) {
        this.naziv = naziv != null ? naziv : "";
    }

    public String getTipNaziv() {
        return tipNaziv != null ? tipNaziv : "";
    }

    public void setTipNaziv(String tipNaziv) {
        this.tipNaziv = tipNaziv != null ? tipNaziv : "";
    }

    public String getOpis() {
        return opis != null ? opis : "";
    }

    public void setOpis(String opis) {
        this.opis = opis != null ? opis : "";
    }

    public String getTisk() {
        return tisk != null ? tisk : "";
    }

    public void setTisk(String tisk) {
        this.tisk = tisk != null ? tisk : "";
    }

    public String getDatumOd() {
        return datumOd != null ? datumOd : "";
    }

    public void setDatumOd(String datumOd) {
        this.datumOd = datumOd != null ? datumOd : "";
    }

    public String getDatumDo() {
        return datumDo != null ? datumDo : "";
    }

    public void setDatumDo(String datumDo) {
        this.datumDo = datumDo != null ? datumDo : "";
    }
}
