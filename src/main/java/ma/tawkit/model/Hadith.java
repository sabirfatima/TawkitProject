package ma.tawkit.model;

public class Hadith {

    private int id;
    private int bookId;
    private Integer number;
    private String textAr;
    private String textFr;
    private String textEn;
    private String source;

    public Hadith() {
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getBookId() {
        return bookId;
    }

    public void setBookId(int bookId) {
        this.bookId = bookId;
    }

    public Integer getNumber() {
        return number;
    }

    public void setNumber(Integer number) {
        this.number = number;
    }

    public String getTextAr() {
        return textAr;
    }

    public void setTextAr(String textAr) {
        this.textAr = textAr;
    }

    public String getTextFr() {
        return textFr;
    }

    public void setTextFr(String textFr) {
        this.textFr = textFr;
    }

    public String getTextEn() {
        return textEn;
    }

    public void setTextEn(String textEn) {
        this.textEn = textEn;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    @Override
    public String toString() {
        return "Hadith{" + "id=" + id + ", bookId=" + bookId + ", number=" + number + ", textAr='" + textAr + "'" + ", textFr='" + textFr + "'" + ", textEn='" + textEn + "'" + ", source='" + source + "'" + "}";
    }
}
