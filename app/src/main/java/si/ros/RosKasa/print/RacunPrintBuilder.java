package si.ros.RosKasa.print;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import si.ros.RosKasa.Globals;
import si.ros.RosKasa.models.NacPlacTp;
import si.ros.RosKasa.models.PlaciloTp;
import si.ros.RosKasa.models.PozicijaTp;
import si.ros.RosKasa.models.RacunTp;
import si.ros.RosKasa.models.LojalnostnaTp;

public class RacunPrintBuilder {

    public static class ReceiptResult {
        private final String textPreview;
        private final byte[] printBytes;

        public ReceiptResult(String textPreview, byte[] printBytes) {
            this.textPreview = textPreview;
            this.printBytes = printBytes;
        }

        public String getTextPreview() {
            return textPreview;
        }

        public byte[] getPrintBytes() {
            return printBytes;
        }
    }

    private static class DavcnaPostavka {
        double stopnja;
        BigDecimal osnova = BigDecimal.ZERO;
        BigDecimal ddv = BigDecimal.ZERO;
        BigDecimal znesek = BigDecimal.ZERO;
    }

    public static ReceiptResult buildReceipt(RacunTp racun, Globals globals, int stKopij) {
        return buildReceipt(racun, globals, stKopij, null);
    }

    public static ReceiptResult buildReceipt(RacunTp racun, Globals globals, int stKopij, PrintDataWS printData) {
        if (racun == null) {
            return new ReceiptResult("", new byte[0]);
        }
        if (globals == null) {
            globals = Globals.getInstance();
        }

        int width = globals.getPrinterSteviloZnakov();
        if (width <= 0) width = 42;
        if (width == 48) width = 42;

        StringBuilder preview = new StringBuilder();
        ByteArrayOutputStream printStream = new ByteArrayOutputStream();

        // Inicializacija tiskalnika (OptiPos / standard ESC/POS)
        try {
            // 1. ESC @ (Hardware reset)
            printStream.write(new byte[]{0x1B, 0x40});

            // 2. OptiPos UTF-8 & multi-byte init (FS & / FS C 255) - kot v Delphi FormKasaMobile.pas PrinterInitESC
            printStream.write(new byte[]{0x1C, 0x26});
            printStream.write(new byte[]{0x1C, 0x43, (byte) 0xFF});

            // 3. Izbira standardnega Font A (12x24) in ponastavitev nacina znakov (ESC M 0, ESC ! 0)
            printStream.write(new byte[]{0x1B, 0x4D, 0x00});
            printStream.write(new byte[]{0x1B, 0x21, 0x00});
        } catch (Exception ignored) {}

        // 4. Custom ESC kode iz MobileSetup (ce obstajajo)
        if (globals.getEscReset() != null && !globals.getEscReset().isEmpty()) {
            writeEsc(printStream, globals.getEscReset());
        }
        if (globals.getEscInitPrint() != null && !globals.getEscInitPrint().isEmpty()) {
            writeEsc(printStream, globals.getEscInitPrint());
        }

        // 1. GLAVA PODJETJA
        String podjetje = globals.getNazivPodjetja();
        if (podjetje == null || podjetje.trim().isEmpty()) podjetje = "ROS d.o.o. ,";
        String obratPE = globals.getNazivObratPE();
        String prodajnoMesto = globals.getNazivProdajnegaMesta();
        String naslovProdajno = globals.getNaslovProdajnega();
        String naslovPodjetje = globals.getNaslovPodjetja();
        String ddv = globals.getDdvStevilka();
        if (ddv == null || ddv.trim().isEmpty()) ddv = "SI32355058";

        // Podjetje (center + dvojna sirina / krepko ce je BOLDNAZIVPODJETJA=D, kot v Delphi PrintAll.pas)
        preview.append(podjetje).append("\n");
        writeEsc(printStream, globals.getEscAlignCenter());
        if (globals.isBoldNazivPodjetja()) {
            if (globals.getEscWidth2xOn() != null && !globals.getEscWidth2xOn().isEmpty()) {
                writeEsc(printStream, globals.getEscWidth2xOn());
            } else {
                writeEsc(printStream, "\u001B!\u0020"); // ESC ! 32 (double width)
            }
            writeEsc(printStream, globals.getEscBoldOn());
        }
        try {
            printStream.write(podjetje.getBytes(StandardCharsets.UTF_8));
            printStream.write(0x0A);
        } catch (Exception ignored) {}
        if (globals.isBoldNazivPodjetja()) {
            if (globals.getEscWidth2xOff() != null && !globals.getEscWidth2xOff().isEmpty()) {
                writeEsc(printStream, globals.getEscWidth2xOff());
            } else {
                writeEsc(printStream, "\u001B!\u0000"); // Normal
            }
            writeEsc(printStream, globals.getEscBoldOff());
        }

        if (obratPE != null && !obratPE.trim().isEmpty()) {
            writeLine(preview, printStream, obratPE.trim(), false, false, globals);
        }
        if (prodajnoMesto != null && !prodajnoMesto.trim().isEmpty()) {
            writeLine(preview, printStream, prodajnoMesto.trim(), false, false, globals);
        }
        if (naslovProdajno != null && !naslovProdajno.trim().isEmpty()) {
            writeLine(preview, printStream, naslovProdajno.trim(), false, false, globals);
        }
        if (naslovPodjetje != null && !naslovPodjetje.trim().isEmpty()) {
            writeLine(preview, printStream, naslovPodjetje.trim(), false, false, globals);
        }
        writeLine(preview, printStream, "IDzaDV : " + ddv.trim(), false, false, globals);
        writeBlankLine(preview, printStream);

        // 2. ŠTEVILKA DOKUMENTA IN REFERENCA
        boolean isFiskal = (racun.getFiskalizacija() != null && racun.getFiskalizacija() == 1)
                || (racun.getfPodpis() != null && !racun.getfPodpis().trim().isEmpty());
        String docTitle;
        if (isFiskal) {
            int pId = (racun.getfPoslovniProstorId() != null && racun.getfPoslovniProstorId() > 0) ? racun.getfPoslovniProstorId() : 0;
            int bId = (racun.getfPosId() != null && racun.getfPosId() > 0) ? racun.getfPosId() : 0;
            int sId = (racun.getfStevilkaRacuna() != null && racun.getfStevilkaRacuna() > 0) ? racun.getfStevilkaRacuna() : racun.getRacunId();
            docTitle = "Račun številka " + pId + "-" + bId + "-" + sId;
        } else {
            docTitle = "Dobavnica številka " + racun.getRacunId();
        }
        writeLine(preview, printStream, docTitle, false, false, globals);
        writeLine(preview, printStream, "Referenčna številka " + racun.getRacunId(), false, false, globals);

        // Storno oznaka
        int stornoRef = (racun.getStornoOriginal() != null && racun.getStornoOriginal() > 0)
                ? racun.getStornoOriginal()
                : (racun.getStornoRacunId() != null && racun.getStornoRacunId() > 0 ? racun.getStornoRacunId() : 0);
        if (stornoRef > 0) {
            writeLine(preview, printStream, "Storno računa: " + stornoRef, true, false, globals);
            if (printData != null && !printData.getStornoRazlog().isEmpty()) {
                writeLine(preview, printStream, "Razlog: " + printData.getStornoRazlog(), false, false, globals);
            }
        }

        // Kopija oznaka
        if (stKopij > 0) {
            writeLine(preview, printStream, "Kopija št.: " + stKopij, true, false, globals);
        }

        // Datum in čas
        Date nowDate = new Date();
        SimpleDateFormat sdfDate = new SimpleDateFormat("dd.MM.yyyy", Locale.US);
        SimpleDateFormat sdfTime = new SimpleDateFormat("HH:mm:ss", Locale.US);
        String datumStr = sdfDate.format(nowDate);
        String uraStr = sdfTime.format(nowDate);
        if (racun.getDatum() != null && !racun.getDatum().trim().isEmpty()) {
            String raw = racun.getDatum().trim();
            if (raw.contains("T")) {
                String dPart = raw.substring(0, raw.indexOf("T"));
                String[] parts = dPart.split("-");
                if (parts.length == 3) {
                    datumStr = parts[2] + "." + parts[1] + "." + parts[0];
                } else {
                    datumStr = dPart;
                }
            } else {
                datumStr = raw;
            }
        }
        if (racun.getUra() != null && !racun.getUra().trim().isEmpty()) {
            String raw = racun.getUra().trim();
            if (raw.contains("T")) {
                uraStr = raw.substring(raw.indexOf("T") + 1);
                if (uraStr.length() > 8) uraStr = uraStr.substring(0, 8);
            } else {
                uraStr = raw;
            }
        }
        Date docDate = parseRacunDateTime(datumStr, uraStr, nowDate);
        writeBlankLine(preview, printStream);
        writeLine(preview, printStream, "Datum " + datumStr + " Ura " + uraStr, false, false, globals);

        // 3. KUPEC / PARTNER (če obstaja dobavnica ali partner na plačilih)
        String partnerNaziv = "";
        String partnerNaslov = "";
        String partnerDavcna = "";
        String stNarocilnice = "";
        if (racun.getRacPlaci() != null) {
            for (PlaciloTp pl : racun.getRacPlaci()) {
                if (pl == null || pl.isRowDeleted()) continue;
                boolean isHotelKreditPl = (pl.getGostPrijavaId() != null && pl.getGostPrijavaId() > 0)
                        || (pl.getHisCenikAi() != null && pl.getHisCenikAi() > 0);
                if (isHotelKreditPl) continue;
                if (pl.getNazivPartner() != null && !pl.getNazivPartner().trim().isEmpty()) {
                    partnerNaziv = pl.getNazivPartner().trim();
                    partnerNaslov = pl.getNaslovPartner() != null ? pl.getNaslovPartner().trim() : "";
                    partnerDavcna = pl.getDavcnaSt() != null ? pl.getDavcnaSt().trim() : "";
                    stNarocilnice = pl.getStNarocilnice() != null ? pl.getStNarocilnice().trim() : "";
                    break;
                }
            }
        }
        boolean hasDavcnaSkupina = printData != null
                && (!printData.getPartnerDSNaziv().isEmpty() || !printData.getPartnerDSDavcna().isEmpty());
        if (partnerNaziv.isEmpty() && printData != null && !printData.getPartnerNaziv().isEmpty()) {
            partnerNaziv = printData.getPartnerNaziv();
            partnerNaslov = printData.getPartnerNaslov();
            partnerDavcna = printData.getPartnerDavcna();
            if (stNarocilnice.isEmpty()) stNarocilnice = printData.getStNarocilnice();
        }
        if (hasDavcnaSkupina) {
            // Skladno z Delphi uPrintData.pas / PrintAll.pas: davčna številka se izpiše pri davčni skupini
            partnerDavcna = "";
        }
        if (!partnerNaziv.isEmpty() || hasDavcnaSkupina) {
            writeBlankLine(preview, printStream);
            writeLine(preview, printStream, "Kupec", false, false, globals);
            if (!partnerNaziv.isEmpty()) {
                writeLine(preview, printStream, partnerNaziv, false, false, globals);
            }
            if (!partnerNaslov.isEmpty()) {
                writeLine(preview, printStream, partnerNaslov, false, false, globals);
            }
            if (!partnerDavcna.isEmpty()) {
                writeLine(preview, printStream, partnerDavcna, false, false, globals);
            }
            if (hasDavcnaSkupina) {
                if (!printData.getPartnerDSNaziv().isEmpty()) {
                    writeLine(preview, printStream, printData.getPartnerDSNaziv(), false, false, globals);
                }
                if (!printData.getPartnerDSNaslov().isEmpty()) {
                    writeLine(preview, printStream, printData.getPartnerDSNaslov(), false, false, globals);
                }
                if (!printData.getPartnerDSDavcna().isEmpty()) {
                    writeLine(preview, printStream, printData.getPartnerDSDavcna(), false, false, globals);
                }
            } else if (printData != null && !printData.getPartnerDavcnaSkupina().isEmpty()) {
                writeLine(preview, printStream, printData.getPartnerDavcnaSkupina(), false, false, globals);
            }
            if (!stNarocilnice.isEmpty() && !"0".equals(stNarocilnice)) {
                writeLine(preview, printStream, "Št. naročilnice: " + stNarocilnice, false, false, globals);
            }
            // Faktura podatki in klavzula (RACUNISOLAHKOFAKTURE=D, Delphi PrintAll.pas)
            if (globals.isRacuniSoLahkoFakture()) {
                int dniVal = globals.getStdNiValuta();
                int fakPartnerId = (racun.getPartnerId() != null) ? racun.getPartnerId() : 0;
                if (racun.getRacPlaci() != null) {
                    for (PlaciloTp pl : racun.getRacPlaci()) {
                        if (pl != null && !pl.isRowDeleted() && pl.getPartnerId() != null && pl.getPartnerId() > 0) {
                            fakPartnerId = pl.getPartnerId();
                            break;
                        }
                    }
                }
                if (dniVal > 0 || (globals.getKlavzulaFaktura() != null && !globals.getKlavzulaFaktura().trim().isEmpty())) {
                    writeLine(preview, printStream, "Datum storitve: " + datumStr, false, false, globals);
                    if (dniVal > 0) {
                        java.util.Calendar calVal = java.util.Calendar.getInstance();
                        calVal.setTime(docDate);
                        calVal.add(java.util.Calendar.DAY_OF_MONTH, dniVal);
                        writeLine(preview, printStream, "Datum valute: " + sdfDate.format(calVal.getTime()), false, false, globals);
                    }
                    if (fakPartnerId > 0) {
                        writeLine(preview, printStream, "Sklic na: " + racun.getRacunId() + "-" + fakPartnerId, false, false, globals);
                    }
                    if (globals.getKlavzulaFaktura() != null && !globals.getKlavzulaFaktura().trim().isEmpty()) {
                        writeWrappedLine(preview, printStream, globals.getKlavzulaFaktura().trim(), width, globals);
                    }
                }
            }
        }

        writeBlankLine(preview, printStream);

        // 4. POSTAVKE (ARTIKLI)
        // Glava tabele artiklov
        String artHeader = formatHeader(width);
        writeLine(preview, printStream, artHeader, false, false, globals);
        writeLine(preview, printStream, makeDashes(width), false, false, globals);

        BigDecimal skupajZnesek = BigDecimal.ZERO;
        BigDecimal skupajPopust = BigDecimal.ZERO;
        BigDecimal skupajPozicPopust = BigDecimal.ZERO;

        Map<Double, DavcnaPostavka> davkiMap = new LinkedHashMap<>();

        if (racun.getRacPozic() != null) {
            java.util.Set<Integer> processedPaketi = new java.util.HashSet<>();

            for (PozicijaTp poz : racun.getRacPozic()) {
                if (poz == null || poz.isRowDeleted()) continue;

                // 1. Davcna evidenca se vedno vodi po posamezni dejanski postavki (po odbitku popustov)
                BigDecimal zn = poz.getZnesek() != null ? poz.getZnesek() : BigDecimal.ZERO;
                BigDecimal popVrstice = (poz.getZnesekPopust() != null ? poz.getZnesekPopust() : BigDecimal.ZERO)
                        .add(poz.getZnesekLojalnost() != null ? poz.getZnesekLojalnost() : BigDecimal.ZERO);
                BigDecimal znNeto = zn.subtract(popVrstice);

                double stopnja = poz.getStopnjaDavka();
                if (stopnja == 0.0 && poz.getTarifaId() != null) {
                    if (poz.getTarifaId() == 1 || poz.getTarifaId() == 40) stopnja = 22.0;
                    else if (poz.getTarifaId() == 2) stopnja = 9.5;
                }
                if (stopnja == 0.0) stopnja = 22.0;

                DavcnaPostavka dp = davkiMap.get(stopnja);
                if (dp == null) {
                    dp = new DavcnaPostavka();
                    dp.stopnja = stopnja;
                    davkiMap.put(stopnja, dp);
                }
                dp.znesek = dp.znesek.add(znNeto);

                // 2. Tiskanje postavk: paketi (PAKET_DISTINCT > 0) se natisnejo združeno kot ena vrstica (Delphi PrintAll.pas)
                if (poz.getPaketDistinct() != null && poz.getPaketDistinct() > 0) {
                    int pDist = poz.getPaketDistinct();
                    if (processedPaketi.contains(pDist)) {
                        continue; // Ta paket je že bil natisnjen
                    }
                    processedPaketi.add(pDist);

                    int pNivo4 = (poz.getPaketNivo4Id() != null && poz.getPaketNivo4Id() > 0) ? poz.getPaketNivo4Id() : 0;
                    String pNaziv = (globals != null && pNivo4 > 0) ? globals.findNazivByNivo4Id(pNivo4) : "";
                    if (pNaziv == null || pNaziv.trim().isEmpty()) {
                        pNaziv = "Paket #" + pNivo4;
                    }

                    double pKol = (poz.getPaketKol() != null && poz.getPaketKol().compareTo(BigDecimal.ZERO) > 0)
                            ? poz.getPaketKol().doubleValue() : 1.0;

                    BigDecimal pZnesek = BigDecimal.ZERO;
                    BigDecimal pPopust = BigDecimal.ZERO;
                    BigDecimal pSamoPozicPopust = BigDecimal.ZERO;

                    for (PozicijaTp comp : racun.getRacPozic()) {
                        if (comp != null && !comp.isRowDeleted() && comp.getPaketDistinct() != null && comp.getPaketDistinct() == pDist) {
                            if (comp.getZnesek() != null) {
                                pZnesek = pZnesek.add(comp.getZnesek());
                            }
                            if (comp.getZnesekPopust() != null && comp.getZnesekPopust().abs().compareTo(BigDecimal.ZERO) > 0) {
                                BigDecimal cp = comp.getZnesekPopust().abs();
                                pPopust = pPopust.add(cp);
                                pSamoPozicPopust = pSamoPozicPopust.add(cp);
                            }
                            if (comp.getZnesekLojalnost() != null && comp.getZnesekLojalnost().abs().compareTo(BigDecimal.ZERO) > 0) {
                                pPopust = pPopust.add(comp.getZnesekLojalnost().abs());
                            }
                        }
                    }

                    BigDecimal pCena = pKol > 0
                            ? pZnesek.add(pPopust).divide(BigDecimal.valueOf(pKol), 2, RoundingMode.HALF_UP)
                            : pZnesek;

                    if (pNaziv.length() > width) {
                        pNaziv = pNaziv.substring(0, width);
                    }
                    writeLine(preview, printStream, pNaziv, false, false, globals);

                    String pLine = formatPositionRow(BigDecimal.ONE, pKol, pCena, pZnesek, width);
                    writeLine(preview, printStream, pLine, false, false, globals);

                    if (pPopust.compareTo(BigDecimal.ZERO) > 0) {
                        skupajPopust = skupajPopust.add(pPopust);
                        skupajPozicPopust = skupajPozicPopust.add(pSamoPozicPopust);
                        writeLine(preview, printStream, "   Popust: -" + formatCurrency(pPopust), false, false, globals);
                    }
                    skupajZnesek = skupajZnesek.add(pZnesek);

                } else {
                    // Standardna posamezna postavka
                    int nivo4 = (poz.getNivo4Id() != null) ? poz.getNivo4Id() : 0;
                    String naziv = (poz.getNaziv() != null) ? poz.getNaziv().trim() : "";
                    if ((naziv.isEmpty() || naziv.startsWith("Artikel #")) && nivo4 > 0 && globals != null) {
                        String lookup = globals.findNazivByNivo4Id(nivo4);
                        if (lookup != null && !lookup.trim().isEmpty()) {
                            naziv = lookup.trim();
                            poz.setNaziv(naziv);
                        }
                    }
                    if (naziv.isEmpty()) {
                        naziv = (nivo4 > 0) ? "Artikel #" + nivo4 : "Artikel";
                        poz.setNaziv(naziv);
                    }
                    if (naziv.length() > width) {
                        naziv = naziv.substring(0, width);
                    }
                    writeLine(preview, printStream, naziv, false, false, globals);

                    BigDecimal ep = poz.getEnotaProdajeId() != null ? poz.getEnotaProdajeId() : BigDecimal.ONE;
                    double kol = poz.getKolicina();
                    BigDecimal cena = poz.getCena() != null ? poz.getCena() : BigDecimal.ZERO;

                    String rowLine = formatPositionRow(ep, kol, cena, zn, width);
                    writeLine(preview, printStream, rowLine, false, false, globals);

                    BigDecimal samoPozPop = poz.getZnesekPopust() != null ? poz.getZnesekPopust().abs() : BigDecimal.ZERO;
                    BigDecimal samoLojPop = poz.getZnesekLojalnost() != null ? poz.getZnesekLojalnost().abs() : BigDecimal.ZERO;
                    BigDecimal pop = samoPozPop.add(samoLojPop);
                    if (pop.compareTo(BigDecimal.ZERO) > 0) {
                        skupajPopust = skupajPopust.add(pop);
                        skupajPozicPopust = skupajPozicPopust.add(samoPozPop);
                        writeLine(preview, printStream, "   Popust: -" + formatCurrency(pop), false, false, globals);
                    }

                    skupajZnesek = skupajZnesek.add(zn);
                }
            }
        }

        // Skladno z Delphi PrintAll.pas in Globals.izracunajSkupniPopustRacuna:
        // Popust 99 (ročni popust 99, popust kupon TIP 3, metoda 26, rabat) je ŽE razporejen v RACPOZIC.ZNESEK_POPUST!
        // Zapis PLACILO_ID = 99 v RACPLACI uporabimo zgolj kot fallback, če na postavkah ZNESEK_POPUST ni bil podan
        // (nikoli ga ne prištevamo dvojno k že seštetemu skupajPozicPopust!).
        if (skupajPozicPopust.compareTo(BigDecimal.ZERO) == 0 && racun.getRacPlaci() != null) {
            for (PlaciloTp pl : racun.getRacPlaci()) {
                if (pl != null && !pl.isRowDeleted() && pl.getPlaciloId() == 99) {
                    BigDecimal p99 = (pl.getZnesek() != null && pl.getZnesek().compareTo(BigDecimal.ZERO) != 0)
                            ? pl.getZnesek().abs()
                            : (pl.getDelniZnesek() != null ? pl.getDelniZnesek().abs() : BigDecimal.ZERO);
                    if (p99.compareTo(BigDecimal.ZERO) > 0) {
                        skupajPopust = skupajPopust.add(p99);
                    }
                }
            }
        }

        // 5. SKUPAJ IN ZA PLAČILO
        writeLine(preview, printStream, makeDashes(width), false, false, globals);
        writeLine(preview, printStream, formatKeyValue("Skupaj", formatCurrency(skupajZnesek), width), false, false, globals);
        if (skupajPopust.compareTo(BigDecimal.ZERO) > 0) {
            // Delphi: če je LOJALNOST_ID > 0, izpišemo naziv lojalnostnega razreda, sicer "Popust"
            String pomnazpopust = "Popust";
            if (racun.getLojalnostId() != null && racun.getLojalnostId() > 0) {
                if (globals != null && globals.hasCachedLojalnostna()) {
                    for (LojalnostnaTp lt : globals.getCachedLojalnostna()) {
                        if (lt != null && lt.getBonitetniRazred() == racun.getLojalnostId()) {
                            if (lt.getNaziv() != null && !lt.getNaziv().trim().isEmpty()) {
                                pomnazpopust = lt.getNaziv().trim();
                                break;
                            }
                        }
                    }
                }
                if ("Popust".equals(pomnazpopust)) {
                    pomnazpopust = "Lojalnost " + racun.getLojalnostId();
                }
            }
            if (pomnazpopust.length() > width - 12) {
                pomnazpopust = pomnazpopust.substring(0, width - 12);
            }
            writeLine(preview, printStream, formatKeyValue(pomnazpopust, "-" + formatCurrency(skupajPopust), width), false, false, globals);
        }

        // "Za plačilo" - povečano na tiskalniku (Double Height font + Bold)
        BigDecimal skupajZaPlacilo = (racun.getZnesek() != null && racun.getZnesek().compareTo(BigDecimal.ZERO) != 0)
                ? racun.getZnesek()
                : skupajZnesek;
        String zaPlaciloVal = formatCurrency(skupajZaPlacilo);
        String zaPlaciloLine = formatKeyValue("Za plačilo", zaPlaciloVal, width);

        // Preview: navadna vrstica
        preview.append(zaPlaciloLine).append("\n");

        // Tiskalnik: Double Height font + Bold (enako kot v Delphi PrintAll.pas / ESC/POS)
        writeEsc(printStream, globals.getEscAlignLeft());
        writeEsc(printStream, globals.getEscBoldOn());
        if (globals.getEscWidth2xOn() != null && !globals.getEscWidth2xOn().isEmpty()) {
            writeEsc(printStream, globals.getEscWidth2xOn());
        }
        try {
            // ESC ! 16 (0x1B, 0x21, 0x10) = Standard ESC/POS Double Height
            printStream.write(new byte[]{0x1B, 0x21, 0x10});
            printStream.write(zaPlaciloLine.getBytes(StandardCharsets.UTF_8));
            printStream.write(0x0A);
            // Ponastavitev nazaj na normalen font
            printStream.write(new byte[]{0x1B, 0x21, 0x00});
        } catch (Exception ignored) {}
        if (globals.getEscWidth2xOff() != null && !globals.getEscWidth2xOff().isEmpty()) {
            writeEsc(printStream, globals.getEscWidth2xOff());
        }
        writeEsc(printStream, globals.getEscBoldOff());

        // 6. PLAČILA
        writeBlankLine(preview, printStream);
        writeLine(preview, printStream, "Plačila", false, false, globals);
        writeLine(preview, printStream, makeDashes(width), false, false, globals);

        boolean needsSignature = false;
        boolean hasPrintedPayment = false;
        if (racun.getRacPlaci() != null && !racun.getRacPlaci().isEmpty()) {
            for (PlaciloTp pl : racun.getRacPlaci()) {
                if (pl == null || pl.isRowDeleted()) continue;
                if (pl.getPlaciloId() == 99) {
                    // POPUST 99 ni plačilo, ampak če gre za akcijski kupon (TIP_AKCIJE=3), izpišemo številko kupona (PrintAll.pas:1364)
                    if (!pl.getKuponId().isEmpty()) {
                        writeLine(preview, printStream, "Kupon: " + pl.getKuponId(), false, false, globals);
                    }
                    continue;
                }

                String plNaziv = "GOTOVINA";
                NacPlacTp np = globals.getPlaciloById(pl.getPlaciloId());
                if (np != null && !np.getNaziv().isEmpty()) {
                    plNaziv = np.getNaziv();
                } else if (pl.getPlaciloId() == 399) {
                    plNaziv = "KREDIT. KARTICA";
                }
                BigDecimal plZn = (pl.getDelniZnesek() != null && pl.getDelniZnesek().compareTo(BigDecimal.ZERO) != 0)
                        ? pl.getDelniZnesek()
                        : (pl.getZnesek() != null && pl.getZnesek().compareTo(BigDecimal.ZERO) != 0
                            ? pl.getZnesek()
                            : BigDecimal.ZERO);
                if (plZn.compareTo(BigDecimal.ZERO) == 0 && skupajZaPlacilo.compareTo(BigDecimal.ZERO) != 0) {
                    plZn = skupajZaPlacilo;
                }
                writeLine(preview, printStream, formatKeyValue(plNaziv, formatCurrency(plZn), width), false, false, globals);
                hasPrintedPayment = true;
                if (!pl.getKuponId().isEmpty()) {
                    writeLine(preview, printStream, "Kupon: " + pl.getKuponId(), false, false, globals);
                }

                // Gost hotela / soba / skupina
                if ((pl.getGostPrijavaId() != null && pl.getGostPrijavaId() > 0) || (pl.getHisCenikAi() != null && pl.getHisCenikAi() > 0)) {
                    if (printData != null && !printData.getPrijavaImeGosta().isEmpty()) {
                        String gostLine = printData.getPrijavaImeGosta();
                        if (gostLine.length() > width) gostLine = gostLine.substring(0, width);
                        writeLine(preview, printStream, gostLine, false, false, globals);
                    } else if (printData != null && !printData.getHisCenikNaziv().isEmpty()) {
                        String skupLine = printData.getHisCenikNaziv();
                        if (skupLine.length() > width) skupLine = skupLine.substring(0, width);
                        writeLine(preview, printStream, skupLine, false, false, globals);
                    }
                    needsSignature = true;
                }

                // Če je dobavnica, nepogodbeni kupec ali PLACILAPODPIS -> zahteva podpis
                if (plNaziv.toUpperCase().contains("DOBAVNICA") || plNaziv.toUpperCase().contains("SOBA")
                        || (pl.getPartnerId() != null && pl.getPartnerId() > 0)
                        || (globals.getPlacilaPodpisId() != null && globals.getPlacilaPodpisId().contains(pl.getPlaciloId()))) {
                    needsSignature = true;
                }
            }
        }
        if (!hasPrintedPayment) {
            writeLine(preview, printStream, formatKeyValue("GOTOVINA", zaPlaciloVal, width), false, false, globals);
        }

        if (needsSignature) {
            writeBlankLine(preview, printStream);
            writeLine(preview, printStream, makeUnderscores(width), false, false, globals);
        }

        // 7. DAVČNA REKAPITULACIJA
        writeBlankLine(preview, printStream);
        writeLine(preview, printStream, formatTaxHeader(width), false, false, globals);
        writeLine(preview, printStream, makeDashes(width), false, false, globals);

        boolean hasDavek0 = false;
        for (DavcnaPostavka dp : davkiMap.values()) {
            BigDecimal sto = BigDecimal.valueOf(dp.stopnja);
            if (sto.compareTo(BigDecimal.ZERO) > 0) {
                // Izračun osnove in DDV: osnova = round(znesek / (1 + stopnja/100), 2)
                BigDecimal divisor = BigDecimal.ONE.add(sto.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
                dp.osnova = dp.znesek.divide(divisor, 2, RoundingMode.HALF_UP);
                dp.ddv = dp.znesek.subtract(dp.osnova);
            } else {
                hasDavek0 = true;
                dp.osnova = dp.znesek;
                dp.ddv = BigDecimal.ZERO;
            }
            writeLine(preview, printStream, formatTaxRow(dp.stopnja, dp.osnova, dp.ddv, dp.znesek, width), false, false, globals);
        }
        if (hasDavek0 && globals.getKlavzulaFakturaDavek0() != null && !globals.getKlavzulaFakturaDavek0().trim().isEmpty()) {
            writeBlankLine(preview, printStream);
            writeWrappedLine(preview, printStream, globals.getKlavzulaFakturaDavek0().trim(), width, globals);
        }

        // 8. FURS FISKALIZACIJA (ZOI, EOR, QR KODA)
        if (isFiskal) {
            writeBlankLine(preview, printStream);
            String zoi = racun.getfPodpis() != null ? racun.getfPodpis().trim() : "";
            String eor = racun.getfOznakaDu() != null ? racun.getfOznakaDu().trim() : "";

            if (!zoi.isEmpty()) {
                writeWrappedLine(preview, printStream, "ZOI: " + zoi, width, globals);
            }
            if (!eor.isEmpty()) {
                writeWrappedLine(preview, printStream, "EOR: " + eor, width, globals);
            }

            // QR koda
            String cleanDavcna = globals.getDavcnaZaFurs();
            if (cleanDavcna == null || cleanDavcna.trim().isEmpty()) {
                cleanDavcna = globals.getDdvStevilka();
            }
            String fursNumericCode = FursQrHelper.pripraviFursKodo(zoi, cleanDavcna, docDate);

            // Preview: tekstualna oznaka QR kode
            preview.append("\n[QR KODA FISKALIZACIJE]\n");

            // Tiskalnik: nativni ESC/POS QR ukazi (Standard vs Star tip 2)
            if (!fursNumericCode.isEmpty()) {
                byte[] qrBytes = (globals.getTipQrKode() == 2)
                        ? FursQrHelper.kreirajStarQrKodoBytes(fursNumericCode)
                        : FursQrHelper.kreirajEscQrKodoBytes(fursNumericCode);
                try {
                    printStream.write(qrBytes);
                    printStream.write(0x0A);
                } catch (Exception ignored) {}
            }
        }

        // 9. NOGA RAČUNA (CRM, STREGEL, ZAHVALE)
        if (printData != null && printData.getCrmIzpisLines() != null && !printData.getCrmIzpisLines().isEmpty()) {
            writeBlankLine(preview, printStream);
            writeLine(preview, printStream, makeDashes(width), false, false, globals);
            for (String crmLine : printData.getCrmIzpisLines()) {
                if (crmLine != null && !crmLine.trim().isEmpty()) {
                    writeWrappedLine(preview, printStream, crmLine.trim(), width, globals);
                }
            }
            writeLine(preview, printStream, makeDashes(width), false, false, globals);
        }

        if (globals.isIzpisOpombaRacun() && racun.getOpomba() != null && !racun.getOpomba().trim().isEmpty()) {
            writeBlankLine(preview, printStream);
            writeLine(preview, printStream, "Opomba:", false, false, globals);
            writeWrappedLine(preview, printStream, racun.getOpomba().trim(), width, globals);
        }

        // Izpis podatkov o koriščeni akciji in kuponu (Delphi PrintAll.pas:866)
        if (globals.isAkcije()) {
            if (racun.getAkcijaId() != null && racun.getAkcijaId() != 0
                    && (racun.getTipAkcije() == null || (racun.getTipAkcije() != 99 && racun.getTipAkcije() != 5))) {
                writeBlankLine(preview, printStream);
                writeLine(preview, printStream, "AKCIJA:  ID: " + racun.getAkcijaId(), false, false, globals);
                String akcNaziv = "";
                if (printData != null) {
                    akcNaziv = !printData.getAkcijaNaziv().isEmpty()
                            ? printData.getAkcijaNaziv().trim()
                            : printData.getAkcijaNazivForId(racun.getAkcijaId()).trim();
                }
                if (!akcNaziv.isEmpty()) {
                    if (akcNaziv.length() > width) {
                        akcNaziv = akcNaziv.substring(0, width);
                    }
                    writeLine(preview, printStream, akcNaziv, false, false, globals);
                }
                if (!racun.getKuponId().isEmpty()) {
                    writeLine(preview, printStream, "KUPON: " + racun.getKuponId(), false, false, globals);
                }
            } else if (racun.getRacPlaci() != null) {
                // Za TIP_AKCIJE = 3 (Popust kupon) sta AKCIJA_ID in KUPON_ID zapisana na RACPLACI
                for (PlaciloTp pl : racun.getRacPlaci()) {
                    if (pl != null && !pl.isRowDeleted()
                            && pl.getAkcijaId() != null && pl.getAkcijaId() > 0
                            && !pl.getKuponId().isEmpty()) {
                        writeBlankLine(preview, printStream);
                        writeLine(preview, printStream, "AKCIJA:  ID: " + pl.getAkcijaId(), false, false, globals);
                        String akcNaziv = (printData != null) ? printData.getAkcijaNazivForId(pl.getAkcijaId()).trim() : "";
                        if (!akcNaziv.isEmpty()) {
                            if (akcNaziv.length() > width) {
                                akcNaziv = akcNaziv.substring(0, width);
                            }
                            writeLine(preview, printStream, akcNaziv, false, false, globals);
                        }
                        writeLine(preview, printStream, "KUPON: " + pl.getKuponId(), false, false, globals);
                    }
                }
            }
        }

        writeBlankLine(preview, printStream);
        String stregel = globals.getNazivStregelVasJe();
        if (stregel != null && !stregel.trim().isEmpty()) {
            String stregelOut = stregel.trim();
            if (globals.isTiskanjeInicialke() && globals.getTekocaOsebaNaziv() != null && !globals.getTekocaOsebaNaziv().trim().isEmpty()) {
                StringBuilder initSb = new StringBuilder();
                for (String part : globals.getTekocaOsebaNaziv().trim().split("\\s+")) {
                    if (!part.isEmpty()) initSb.append(Character.toUpperCase(part.charAt(0)));
                }
                stregelOut = stregelOut + " " + globals.getTekocaOsebaId() + " " + initSb.toString();
            }
            writeLine(preview, printStream, stregelOut, false, false, globals);
        }

        if (globals.getNazivZahvala1() != null && !globals.getNazivZahvala1().trim().isEmpty()) {
            writeLine(preview, printStream, globals.getNazivZahvala1().trim(), false, false, globals);
        }
        if (globals.getNazivZahvala2() != null && !globals.getNazivZahvala2().trim().isEmpty()) {
            writeLine(preview, printStream, globals.getNazivZahvala2().trim(), false, false, globals);
        }
        if (globals.getNazivZahvala3() != null && !globals.getNazivZahvala3().trim().isEmpty()) {
            writeLine(preview, printStream, globals.getNazivZahvala3().trim(), false, false, globals);
        }
        if (globals.getNazivZahvala4() != null && !globals.getNazivZahvala4().trim().isEmpty()) {
            writeLine(preview, printStream, globals.getNazivZahvala4().trim(), false, false, globals);
        }

        if (racun.getZnesek() != null && racun.getZnesek().compareTo(BigDecimal.ZERO) < 0 && globals.getTekocaOsebaNaziv() != null && !globals.getTekocaOsebaNaziv().trim().isEmpty()) {
            writeLine(preview, printStream, "Storniral: " + globals.getTekocaOsebaNaziv().trim(), false, false, globals);
        }

        if (globals.getDpoVr1() != null && !globals.getDpoVr1().trim().isEmpty()) {
            writeLine(preview, printStream, globals.getDpoVr1().trim(), false, false, globals);
            if (globals.getDpoVr2() != null && !globals.getDpoVr2().trim().isEmpty()) writeLine(preview, printStream, globals.getDpoVr2().trim(), false, false, globals);
            if (globals.getDpoVr3() != null && !globals.getDpoVr3().trim().isEmpty()) writeLine(preview, printStream, globals.getDpoVr3().trim(), false, false, globals);
            if (globals.getDpoVr4() != null && !globals.getDpoVr4().trim().isEmpty()) writeLine(preview, printStream, globals.getDpoVr4().trim(), false, false, globals);
            if (globals.getDpoVr5() != null && !globals.getDpoVr5().trim().isEmpty()) writeLine(preview, printStream, globals.getDpoVr5().trim(), false, false, globals);
            if (globals.getDpoVr6() != null && !globals.getDpoVr6().trim().isEmpty()) writeLine(preview, printStream, globals.getDpoVr6().trim(), false, false, globals);
        }

        // 10. POS TERMINAL SLIP (Ema2 / Worldline) - ČISTO NA KONCU RAČUNA
        boolean allowSlip = !globals.isSixTap() || globals.isSixTapPrint() || globals.isPrintamSlipNaRacun();
        if (allowSlip && printData != null && !printData.getSlipString().isEmpty()) {
            boolean hasCardPayment = false;
            if (racun != null && racun.getRacPlaci() != null) {
                for (PlaciloTp pl : racun.getRacPlaci()) {
                    if (pl != null) {
                        si.ros.RosKasa.models.NacPlacTp np = globals.getPlaciloById(pl.getPlaciloId());
                        String plNaz = (np != null && np.getNaziv() != null) ? np.getNaziv() : "";
                        int metoda = (np != null) ? np.getMetoda() : globals.placilometoda(pl.getPlaciloId());
                        if (metoda == 3 || metoda == 14 || pl.getPlaciloId() == 399 || pl.getPlaciloId() == 2
                                || (pl.getMRef() != null && !pl.getMRef().trim().isEmpty())
                                || plNaz.toUpperCase().contains("KART") || plNaz.toUpperCase().contains("POS")) {
                            hasCardPayment = true;
                            break;
                        }
                    }
                }
            }
            if (hasCardPayment) {
                String cleanSlip = si.ros.RosKasa.payment.SixTapPaymentService.cleanSlipText(printData.getSlipString());
                if (!cleanSlip.isEmpty()) {
                    writeBlankLine(preview, printStream);
                    writeLine(preview, printStream, makeDashes(width), false, false, globals);
                    writeLine(preview, printStream, "POS TRANSAKCIJA (SLIP):", true, false, globals);
                    String[] slipLines = cleanSlip.split("\r?\n");
                    for (String sLine : slipLines) {
                        if (sLine != null && !sLine.trim().isEmpty()) {
                            writeLine(preview, printStream, sLine.trim(), false, false, globals);
                        }
                    }
                    writeLine(preview, printStream, makeDashes(width), false, false, globals);
                }
            }
        }

        // Odrez papirja
        writeBlankLine(preview, printStream);
        writeBlankLine(preview, printStream);
        if (globals.getEscCut() != null && !globals.getEscCut().isEmpty()) {
            writeEsc(printStream, globals.getEscCut());
        } else {
            writeEsc(printStream, "\n\n\n\n");
            // Standard ESC/POS partial cut: GS V 0
            try {
                printStream.write(new byte[]{0x1D, 0x56, 0x00});
            } catch (Exception ignored) {}
        }

        return new ReceiptResult(preview.toString(), printStream.toByteArray());
    }

    private static void writeLine(StringBuilder preview, ByteArrayOutputStream printStream, String line, boolean bold, boolean center, Globals g) {
        if (line == null) line = "";
        preview.append(line).append("\n");

        try {
            if (center && g.getEscAlignCenter() != null && !g.getEscAlignCenter().isEmpty()) {
                writeEsc(printStream, g.getEscAlignCenter());
            } else if (g.isPrintAlignLeft() && g.getEscAlignLeft() != null && !g.getEscAlignLeft().isEmpty()) {
                writeEsc(printStream, g.getEscAlignLeft());
            }

            if (bold && g.getEscBoldOn() != null && !g.getEscBoldOn().isEmpty()) {
                writeEsc(printStream, g.getEscBoldOn());
            }

            printStream.write(line.getBytes(StandardCharsets.UTF_8));
            printStream.write(0x0A); // Novi red

            if (bold && g.getEscBoldOff() != null && !g.getEscBoldOff().isEmpty()) {
                writeEsc(printStream, g.getEscBoldOff());
            }
        } catch (Exception ignored) {}
    }

    private static void writeWrappedLine(StringBuilder preview, ByteArrayOutputStream printStream, String line, int width, Globals g) {
        if (line == null) return;
        while (line.length() > width) {
            String part = line.substring(0, width);
            writeLine(preview, printStream, part, false, false, g);
            line = line.substring(width);
        }
        if (!line.isEmpty()) {
            writeLine(preview, printStream, line, false, false, g);
        }
    }

    private static void writeBlankLine(StringBuilder preview, ByteArrayOutputStream printStream) {
        preview.append("\n");
        try {
            printStream.write(0x0A);
        } catch (Exception ignored) {}
    }

    private static void writeEsc(ByteArrayOutputStream printStream, String escStr) {
        if (escStr == null || escStr.isEmpty()) return;
        try {
            printStream.write(escStr.getBytes(StandardCharsets.ISO_8859_1));
        } catch (Exception ignored) {}
    }

    private static String formatHeader(int width) {
        // Naziv (10) Kol (9) Cena (8) Vred. (5) = 32
        return padRight("Naziv", 10) + padRight("Kol", 9) + padRight("Cena", 8) + padRight("Vred.", 5);
    }

    private static String formatPositionRow(BigDecimal ep, double kol, BigDecimal cena, BigDecimal znesek, int width) {
        // "   1,00*  1,00     4,50     4,50"
        String epStr = String.format(Locale.US, "%.2f*", ep.doubleValue());
        String kolStr = String.format(Locale.US, "%.2f", kol);
        String cenaStr = formatCurrency(cena);
        String znStr = formatCurrency(znesek);

        return "   " + padRight(epStr, 7) + padRight(kolStr, 6) + padLeft(cenaStr, 8) + padLeft(znStr, 8);
    }

    private static String formatKeyValue(String key, String value, int width) {
        int space = width - key.length() - value.length();
        if (space < 1) space = 1;
        StringBuilder sb = new StringBuilder();
        sb.append(key);
        for (int i = 0; i < space; i++) sb.append(' ');
        sb.append(value);
        return sb.toString();
    }

    private static String formatTaxHeader(int width) {
        if (width >= 42) {
            // Stopnja (7) + Osnova (13) + DDV (9) + Znesek (13) = 42 (enako kot Delphi PrintAll.pas)
            return padRight("Stopnja", 7) + padLeft("Osnova", 13) + padLeft("DDV", 9) + padLeft("Znesek", 13);
        }
        // 32: Stopnja (8) + Osnova (8) + DDV (6) + Znesek (10)
        return padRight("Stopnja", 8) + padLeft("Osnova", 8) + padLeft("DDV", 6) + padLeft("Znesek", 10);
    }

    private static String formatTaxRow(double stopnja, BigDecimal osnova, BigDecimal ddv, BigDecimal znesek, int width) {
        String sStr = String.format(Locale.US, "%.2f", stopnja).replace('.', ',');
        String oStr = formatCurrency(osnova);
        String dStr = formatCurrency(ddv);
        String zStr = formatCurrency(znesek);

        if (width >= 42) {
            return padLeft(sStr, 7) + padLeft(oStr, 13) + padLeft(dStr, 9) + padLeft(zStr, 13);
        }
        return padLeft(sStr, 6) + "  " + padLeft(oStr, 8) + padLeft(dStr, 7) + padLeft(zStr, 9);
    }

    private static String formatCurrency(BigDecimal bd) {
        if (bd == null) return "0,00";
        return String.format(Locale.US, "%.2f", bd.doubleValue()).replace('.', ',');
    }

    private static String makeDashes(int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) sb.append('-');
        return sb.toString();
    }

    private static String makeUnderscores(int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) sb.append('_');
        return sb.toString();
    }

    private static String padRight(String s, int n) {
        if (s == null) s = "";
        if (s.length() >= n) return s;
        StringBuilder sb = new StringBuilder(s);
        while (sb.length() < n) sb.append(' ');
        return sb.toString();
    }

    private static Date parseRacunDateTime(String datumStr, String uraStr, Date fallback) {
        if (datumStr == null || datumStr.trim().isEmpty()) {
            return fallback;
        }
        String cleanDate = datumStr.trim();
        String cleanTime = (uraStr != null && !uraStr.trim().isEmpty()) ? uraStr.trim() : "00:00:00";
        // Odstrani morebitne milisekunde ali časovni pas iz ure
        int dotIdx = cleanTime.indexOf('.');
        if (dotIdx > 0) cleanTime = cleanTime.substring(0, dotIdx);
        int zIdx = cleanTime.indexOf('Z');
        if (zIdx > 0) cleanTime = cleanTime.substring(0, zIdx);
        int plusIdx = cleanTime.indexOf('+');
        if (plusIdx > 0) cleanTime = cleanTime.substring(0, plusIdx);

        String combined = cleanDate + " " + cleanTime;
        String[] patterns = {
                "dd.MM.yyyy HH:mm:ss",
                "dd.MM.yyyy HH:mm",
                "yyyy-MM-dd HH:mm:ss",
                "yyyy-MM-dd HH:mm"
        };
        for (String pattern : patterns) {
            try {
                SimpleDateFormat sdf = new SimpleDateFormat(pattern, Locale.US);
                sdf.setLenient(false);
                Date parsed = sdf.parse(combined);
                if (parsed != null) {
                    return parsed;
                }
            } catch (Exception ignored) {}
        }
        return fallback;
    }

    private static String padLeft(String s, int n) {
        if (s == null) s = "";
        if (s.length() >= n) return s;
        StringBuilder sb = new StringBuilder();
        while (sb.length() < n - s.length()) sb.append(' ');
        sb.append(s);
        return sb.toString();
    }
}
