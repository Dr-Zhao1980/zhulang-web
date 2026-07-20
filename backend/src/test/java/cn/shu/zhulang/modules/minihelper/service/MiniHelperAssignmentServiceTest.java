package cn.shu.zhulang.modules.minihelper.service;

import cn.shu.zhulang.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class MiniHelperAssignmentServiceTest {
    private final MiniHelperAssignmentService service = new MiniHelperAssignmentService();

    @Test
    void randomModeAlwaysProducesOneSattoloCycleForOddAndEvenSizes() {
        for (int size = 2; size <= 35; size++) {
            List<Long> ids = IntStream.rangeClosed(1, size).mapToObj(i -> (long) i).toList();
            for (int seed = 0; seed < 30; seed++) {
                Map<Long, Long> result = service.pair(
                        ids.stream().map(id -> new MiniHelperAssignmentService.Candidate(id, "UNKNOWN")).toList(),
                        MiniHelperAssignmentService.PairingMode.RANDOM,
                        new Random(seed));
                assertBijectionWithoutSelf(ids, result);
                Set<Long> visited = new HashSet<>();
                Long current = ids.get(0);
                for (int step = 0; step < size; step++) {
                    assertTrue(visited.add(current), "单环不能提前回到已访问成员");
                    current = result.get(current);
                }
                assertEquals(ids.get(0), current);
                assertEquals(size, visited.size(), "Sattolo 结果必须覆盖同一个完整闭环");
            }
        }
    }

    @Test
    void genderModeIsBijectiveWithoutSelfAndMaximizesCrossGenderPairs() {
        int[][] scenarios = {{1, 1}, {2, 1}, {1, 4}, {3, 3}, {8, 2}, {5, 0}, {0, 5}, {7, 6}};
        for (int[] scenario : scenarios) {
            int maleCount = scenario[0];
            int femaleCount = scenario[1];
            List<MiniHelperAssignmentService.Candidate> candidates = new ArrayList<>();
            long id = 1;
            for (int i = 0; i < maleCount; i++) candidates.add(new MiniHelperAssignmentService.Candidate(id++, "MALE"));
            for (int i = 0; i < femaleCount; i++) candidates.add(new MiniHelperAssignmentService.Candidate(id++, "FEMALE"));
            for (int seed = 0; seed < 30; seed++) {
                Map<Long, Long> result = service.pair(candidates,
                        MiniHelperAssignmentService.PairingMode.GENDER, new Random(seed));
                List<Long> ids = candidates.stream().map(MiniHelperAssignmentService.Candidate::userId).toList();
                assertBijectionWithoutSelf(ids, result);
                Map<Long, String> genders = new HashMap<>();
                candidates.forEach(candidate -> genders.put(candidate.userId(), candidate.gender()));
                long crossGender = result.entrySet().stream()
                        .filter(entry -> !genders.get(entry.getKey()).equals(genders.get(entry.getValue())))
                        .count();
                assertEquals(2L * Math.min(maleCount, femaleCount), crossGender,
                        "跨性别配对数应达到一一映射下的理论最大值");
            }
        }
    }

    @Test
    void genderModeRejectsIncompleteGenderAndPairingRejectsZeroOrOneMember() {
        assertThrows(BusinessException.class, () -> service.pair(List.of(),
                MiniHelperAssignmentService.PairingMode.RANDOM, new Random(1)));
        assertThrows(BusinessException.class, () -> service.pair(
                List.of(new MiniHelperAssignmentService.Candidate(1L, "MALE")),
                MiniHelperAssignmentService.PairingMode.RANDOM, new Random(1)));
        assertThrows(BusinessException.class, () -> service.pair(List.of(
                        new MiniHelperAssignmentService.Candidate(1L, "MALE"),
                        new MiniHelperAssignmentService.Candidate(2L, "UNKNOWN")),
                MiniHelperAssignmentService.PairingMode.GENDER, new Random(1)));
    }

    @Test
    void balancedGroupsCoverEveryMemberExactlyOnceAndDifferByAtMostOne() {
        for (int memberCount = 2; memberCount <= 60; memberCount++) {
            List<Long> ids = IntStream.rangeClosed(1, memberCount).mapToObj(i -> (long) i).toList();
            for (int groupCount = 2; groupCount <= Math.min(memberCount, 12); groupCount++) {
                var assignments = service.balancedGroups(ids, groupCount,
                        new Random(memberCount * 1000L + groupCount));
                assertEquals(memberCount, assignments.size());
                assertEquals(new HashSet<>(ids), assignments.stream()
                        .map(MiniHelperAssignmentService.GroupAssignment::userId)
                        .collect(java.util.stream.Collectors.toSet()));
                Map<Integer, Long> sizes = new HashMap<>();
                assignments.forEach(assignment -> sizes.merge(assignment.groupNumber(), 1L, Long::sum));
                assertEquals(groupCount, sizes.size());
                long min = Collections.min(sizes.values());
                long max = Collections.max(sizes.values());
                assertTrue(max - min <= 1, "均衡分组人数差不能超过1");
            }
        }
    }

    @Test
    void balancedGroupsRejectInvalidCountsAndDuplicateMembers() {
        assertThrows(BusinessException.class,
                () -> service.balancedGroups(List.of(1L, 2L), 1, new Random(1)));
        assertThrows(BusinessException.class,
                () -> service.balancedGroups(List.of(1L, 2L), 3, new Random(1)));
        assertThrows(BusinessException.class,
                () -> service.balancedGroups(List.of(1L, 1L), 2, new Random(1)));
    }

    private void assertBijectionWithoutSelf(List<Long> ids, Map<Long, Long> result) {
        assertEquals(new HashSet<>(ids), result.keySet());
        assertEquals(new HashSet<>(ids), new HashSet<>(result.values()));
        result.forEach((member, master) -> assertNotEquals(member, master));
    }
}
