package com.garment.recruit.admin;

import java.util.List;
import java.util.Optional;

public final class ReviewReasons {
    private ReviewReasons() {}

    public static final List<Reason> ALL = List.of(
            new Reason("R01", "联系方式缺失/无效", "请填写真实可联系到您的手机号"),
            new Reason("R02", "内容不完整", "请补充岗位、面积、价格、地址等关键信息"),
            new Reason("R03", "分类/区域错误", "请选择正确的分类和区域"),
            new Reason("R04", "图片不合规", "请上传清晰、与内容相关的图片，最多 6 张"),
            new Reason("R05", "重复发布/刷屏", "相同内容请勿重复发布"),
            new Reason("R06", "虚假/夸大/无法核实", "请提供真实信息，虚假信息将被下架"),
            new Reason("R07", "涉嫌押金/培训费/黑中介", "平台禁止收取押金、培训费等，请修改"),
            new Reason("R08", "违法违规/敏感内容", "内容违反平台规则或法律法规"),
            new Reason("R09", "广告法违规", "请勿使用“最”“第一”等绝对化用语"),
            new Reason("R10", "其他", "管理员填写具体说明")
    );

    public static Optional<Reason> find(String code) {
        if (code == null) return Optional.empty();
        return ALL.stream().filter(reason -> reason.code().equalsIgnoreCase(code.trim())).findFirst();
    }

    public static String label(String code) {
        return find(code).map(Reason::label).orElse("其他");
    }

    public record Reason(String code, String label, String userMessage) {}
}
