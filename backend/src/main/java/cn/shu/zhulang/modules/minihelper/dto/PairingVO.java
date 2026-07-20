package cn.shu.zhulang.modules.minihelper.dto;

public record PairingVO(
        Long id,
        SafeUserVO member,
        SafeUserVO master
) {
}
