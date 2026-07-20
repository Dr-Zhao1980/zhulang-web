package cn.shu.zhulang.modules.minihelper.service;

import cn.shu.zhulang.common.exception.BusinessException;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;

@Service
public class MiniHelperAssignmentService {
    public enum PairingMode { RANDOM, GENDER }

    public record Candidate(Long userId, String gender) {
    }

    public record GroupAssignment(Long userId, int groupNumber) {
    }

    public List<GroupAssignment> balancedGroups(List<Long> rawMemberIds, int groupCount) {
        return balancedGroups(rawMemberIds, groupCount, ThreadLocalRandom.current());
    }

    public List<GroupAssignment> balancedGroups(List<Long> rawMemberIds, int groupCount, RandomGenerator random) {
        List<Long> memberIds = validatedIds(rawMemberIds);
        if (groupCount < 2) throw new BusinessException("分组数至少为2");
        if (groupCount > memberIds.size()) throw new BusinessException("分组数不能超过参与人数");
        shuffle(memberIds, random);
        List<GroupAssignment> result = new ArrayList<>(memberIds.size());
        for (int index = 0; index < memberIds.size(); index++) {
            result.add(new GroupAssignment(memberIds.get(index), index % groupCount + 1));
        }
        return result;
    }

    public Map<Long, Long> pair(List<Candidate> candidates, PairingMode mode) {
        return pair(candidates, mode, ThreadLocalRandom.current());
    }

    public Map<Long, Long> pair(List<Candidate> rawCandidates, PairingMode mode, RandomGenerator random) {
        if (rawCandidates == null || rawCandidates.size() < 2) {
            throw new BusinessException("至少需要2名活动成员才能匹配天使主人");
        }
        List<Candidate> candidates = new ArrayList<>(rawCandidates);
        Set<Long> uniqueIds = new HashSet<>();
        for (Candidate candidate : candidates) {
            if (candidate == null || candidate.userId() == null || !uniqueIds.add(candidate.userId())) {
                throw new BusinessException("活动成员数据重复或不完整");
            }
        }
        return mode == PairingMode.GENDER
                ? genderPairing(candidates, random)
                : randomSingleCycle(candidates.stream().map(Candidate::userId).toList(), random);
    }

    /** Sattolo 洗牌产生一个严格的 n 元单环，而不只是任意无固定点排列。 */
    public Map<Long, Long> randomSingleCycle(List<Long> rawMemberIds, RandomGenerator random) {
        List<Long> original = validatedIds(rawMemberIds);
        if (original.size() < 2) throw new BusinessException("至少需要2名活动成员才能匹配天使主人");
        List<Long> masters = new ArrayList<>(original);
        for (int i = masters.size() - 1; i > 0; i--) {
            int j = random.nextInt(i);
            Collections.swap(masters, i, j);
        }
        Map<Long, Long> result = new LinkedHashMap<>();
        for (int index = 0; index < original.size(); index++) {
            result.put(original.get(index), masters.get(index));
        }
        return result;
    }

    private Map<Long, Long> genderPairing(List<Candidate> candidates, RandomGenerator random) {
        List<Long> males = new ArrayList<>();
        List<Long> females = new ArrayList<>();
        for (Candidate candidate : candidates) {
            String gender = normalizeGender(candidate.gender());
            if ("MALE".equals(gender)) males.add(candidate.userId());
            else if ("FEMALE".equals(gender)) females.add(candidate.userId());
            else throw new BusinessException("按性别匹配前，请先补全所有活动成员的性别");
        }
        List<Long> majority = males.size() >= females.size() ? males : females;
        List<Long> minority = males.size() >= females.size() ? females : males;
        majority = new ArrayList<>(majority);
        minority = new ArrayList<>(minority);
        shuffle(majority, random);
        shuffle(minority, random);

        Map<Long, Long> result = new LinkedHashMap<>();
        Set<Long> usedMasters = new HashSet<>();
        for (int index = 0; index < minority.size(); index++) {
            Long master = majority.get(index);
            result.put(minority.get(index), master);
            usedMasters.add(master);
        }

        List<Long> remainingRecipients = new ArrayList<>(majority);
        List<Long> remainingMasters = candidates.stream().map(Candidate::userId)
                .filter(id -> !usedMasters.contains(id)).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        Map<Long, Long> remaining = perfectDerangement(remainingRecipients, remainingMasters, random);
        result.putAll(remaining);
        return result;
    }

    private Map<Long, Long> perfectDerangement(List<Long> recipients, List<Long> masters, RandomGenerator random) {
        Map<Long, List<Long>> preferences = new HashMap<>();
        for (Long recipient : recipients) {
            List<Long> candidates = masters.stream().filter(master -> !master.equals(recipient))
                    .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
            shuffle(candidates, random);
            preferences.put(recipient, candidates);
        }
        List<Long> processingOrder = new ArrayList<>(recipients);
        shuffle(processingOrder, random);
        Map<Long, Long> masterToRecipient = new HashMap<>();
        for (Long recipient : processingOrder) {
            if (!augment(recipient, preferences, masterToRecipient, new HashSet<>())) {
                throw new BusinessException("当前成员构成无法完成无重复匹配");
            }
        }
        Map<Long, Long> result = new LinkedHashMap<>();
        masterToRecipient.forEach((master, recipient) -> result.put(recipient, master));
        return result;
    }

    private boolean augment(Long recipient, Map<Long, List<Long>> preferences,
                            Map<Long, Long> masterToRecipient, Set<Long> visitedMasters) {
        for (Long master : preferences.getOrDefault(recipient, List.of())) {
            if (!visitedMasters.add(master)) continue;
            Long displaced = masterToRecipient.get(master);
            if (displaced == null || augment(displaced, preferences, masterToRecipient, visitedMasters)) {
                masterToRecipient.put(master, recipient);
                return true;
            }
        }
        return false;
    }

    private List<Long> validatedIds(List<Long> rawMemberIds) {
        if (rawMemberIds == null || rawMemberIds.isEmpty()) throw new BusinessException("活动暂无可用成员");
        List<Long> ids = new ArrayList<>(rawMemberIds);
        if (ids.stream().anyMatch(Objects::isNull) || new HashSet<>(ids).size() != ids.size()) {
            throw new BusinessException("活动成员数据重复或不完整");
        }
        return ids;
    }

    private String normalizeGender(String gender) {
        if (gender == null) return "UNKNOWN";
        return switch (gender.trim().toUpperCase(Locale.ROOT)) {
            case "MALE", "M", "男", "BOY" -> "MALE";
            case "FEMALE", "F", "女", "GIRL" -> "FEMALE";
            default -> "UNKNOWN";
        };
    }

    private <T> void shuffle(List<T> values, RandomGenerator random) {
        for (int i = values.size() - 1; i > 0; i--) {
            Collections.swap(values, i, random.nextInt(i + 1));
        }
    }
}
