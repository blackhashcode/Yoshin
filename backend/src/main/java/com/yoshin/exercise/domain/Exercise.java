package com.yoshin.exercise.domain;

import com.yoshin.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "exercise")
public class Exercise extends BaseEntity {

    @Column(name = "title_en", nullable = false)
    private String titleEn;

    @Column(name = "title_bn")
    private String titleBn;

    @Column(name = "title_ja")
    private String titleJa;

    @Column(name = "video_url")
    private String videoUrl;

    @Column(name = "duration_minutes", nullable = false)
    private short durationMinutes;

    /** JSON array of safety questions, e.g. {@code [{"key":"exercise.safety.chestPain"}]}. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "safety_questions", nullable = false)
    private String safetyQuestions = "[]";

    protected Exercise() {}

    public Exercise(String titleEn, int durationMinutes) {
        this.titleEn = titleEn;
        this.durationMinutes = (short) durationMinutes;
    }

    public String getTitleEn() { return titleEn; }
    public String getTitleBn() { return titleBn; }
    public String getTitleJa() { return titleJa; }
    public String getVideoUrl() { return videoUrl; }
    public int getDurationMinutes() { return durationMinutes; }
    public String getSafetyQuestions() { return safetyQuestions; }

    public void setTitleEn(String titleEn) { this.titleEn = titleEn; }
    public void setTitleBn(String titleBn) { this.titleBn = titleBn; }
    public void setTitleJa(String titleJa) { this.titleJa = titleJa; }
    public void setVideoUrl(String videoUrl) { this.videoUrl = videoUrl; }
    public void setDurationMinutes(int durationMinutes) { this.durationMinutes = (short) durationMinutes; }
    public void setSafetyQuestions(String safetyQuestionsJson) { this.safetyQuestions = safetyQuestionsJson; }
}
