package xyz.ncookie.stargazer.domain.recommend.model;

/**
 * 명소의 편의 정보. 확인하지 못한 항목은 비어 있고, 셋 다 비어 있으면 이 값 자체가 없다.
 *
 * @param restroom  AVAILABLE, LOCKED_AT_NIGHT, NONE 중 하나
 * @param parking   주차 규모와 요금을 적은 짧은 글
 * @param overnight CAR_CAMPING_OK, NO_CAMPING_COOKING 중 하나
 * @param checkedOn 마지막으로 확인한 날(yyyy-MM-dd)
 */
public record PlaceAmenities(String restroom, String parking, String overnight, String checkedOn) {
}
