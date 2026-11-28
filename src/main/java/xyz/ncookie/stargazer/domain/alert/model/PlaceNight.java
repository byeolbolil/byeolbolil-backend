package xyz.ncookie.stargazer.domain.alert.model;

import java.time.Instant;
import java.time.LocalDate;

import xyz.ncookie.stargazer.domain.recommend.model.RecommendationLevel;

/**
 * 저장한 장소 하나의 하룻밤 평가에서 알림에 쓰는 것만 추린 값.
 *
 * @param quality   같은 등급 안에서 가장 좋은 곳을 고르는 데 쓴다(NightAssessment.quality)
 * @param clearFrom 추천 구간이 시작하는 시각. 맑은 구간이 없으면 null
 */
public record PlaceNight(AlertPlace place, LocalDate date, RecommendationLevel level, double quality, Instant clearFrom) {
}
