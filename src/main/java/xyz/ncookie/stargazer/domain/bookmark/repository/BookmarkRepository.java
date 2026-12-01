package xyz.ncookie.stargazer.domain.bookmark.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import xyz.ncookie.stargazer.domain.bookmark.entity.Bookmark;
import xyz.ncookie.stargazer.domain.bookmark.entity.BookmarkType;

@Repository
public interface BookmarkRepository extends JpaRepository<Bookmark, Long> {

	List<Bookmark> findAllByMember_Id(Long memberId);

	List<Bookmark> findAllByMember_IdAndType(Long memberId, BookmarkType type);

	List<Bookmark> findAllByMember_IdAndAlertEnabledTrue(Long memberId);

	void deleteAllByMember_Id(Long memberId);
}
