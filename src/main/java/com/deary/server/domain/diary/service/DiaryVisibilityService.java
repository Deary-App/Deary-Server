package com.deary.server.domain.diary.service;

import com.deary.server.domain.diary.entity.Diary;
import com.deary.server.domain.group.service.GroupService;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 기록 보기 권한을 한 곳에서 판단한다. 보는 사람의 그룹을 채워 Diary.isVisibleTo를 부른다.
 * 탐색·공개 상세·교정 선점·제출·내 첨삭 활동·신고가 모두 여기를 거친다.
 */
@Service
@RequiredArgsConstructor
public class DiaryVisibilityService {

	private final GroupService groupService;

	@Transactional(readOnly = true)
	public boolean isVisible(Long viewerId, Diary diary) {
		if (diary.isWrittenBy(viewerId)) {
			return true;
		}
		return diary.isVisibleTo(viewerId, findViewerGroupIds(viewerId, diary));
	}

	/**
	 * 숨김·정지 때문이 아니라 공개 범위 때문에 볼 수 없는지. 교정하던 중 작성자가 범위를 바꾼 경우를 알려 줄 때 쓴다.
	 */
	@Transactional(readOnly = true)
	public boolean isHiddenByAudience(Long viewerId, Diary diary) {
		return !diary.isHidden() && !diary.getUser().isSuspended() && !isVisible(viewerId, diary);
	}

	private Set<Long> findViewerGroupIds(Long viewerId, Diary diary) {
		return diary.isPublic() || diary.getDiaryGroups().isEmpty() ? Set.of() : groupService.findAllMyGroupId(viewerId);
	}

}
