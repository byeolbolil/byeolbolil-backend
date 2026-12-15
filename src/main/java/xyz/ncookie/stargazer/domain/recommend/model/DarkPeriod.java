package xyz.ncookie.stargazer.domain.recommend.model;

import java.time.LocalDate;

/**
 * 달이 별 보기를 방해하지 않는 밤이 이어지는 기간. 날씨는 보지 않은 값이다.
 *
 * @param from  첫 밤
 * @param until 마지막 밤(그날 포함)
 */
public record DarkPeriod(LocalDate from, LocalDate until) {}
