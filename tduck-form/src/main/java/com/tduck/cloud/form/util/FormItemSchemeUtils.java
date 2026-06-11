package com.tduck.cloud.form.util;

import com.tduck.cloud.form.entity.UserFormItemEntity;
import com.tduck.cloud.form.entity.enums.FormItemTypeEnum;

import java.util.*;

/**
 * 表单项 scheme 初始化工具
 * 为不同类型的表单项提供默认 scheme 结构，确保前端可以正确渲染
 */
public class FormItemSchemeUtils {

    private FormItemSchemeUtils() {
    }

    /**
     * 初始化表单项的 scheme，如果 scheme 为 null 则设置默认值
     *
     * @param item 表单项
     */
    public static void initScheme(UserFormItemEntity item) {
        if (item.getScheme() != null) {
            return;
        }
        item.setScheme(buildDefaultScheme(item.getType()));
    }

    /**
     * 校验表单项 scheme 是否符合前端组件要求
     *
     * @param item 表单项
     * @return 校验失败信息，null 表示校验通过
     */
    public static String validateScheme(UserFormItemEntity item) {
        if (item.getType() == null) {
            return "表单项类型不能为空";
        }
        Map<String, Object> scheme = item.getScheme();
        if (scheme == null || scheme.isEmpty()) {
            return String.format("表单项[%s]的scheme不能为空，请按组件格式传入", item.getFormItemId());
        }
        // 所有类型的 scheme 必须包含 config，前端渲染直接访问 scheme.config.*
        if (!scheme.containsKey("config") || !(scheme.get("config") instanceof Map)) {
            return String.format("表单项[%s]的scheme必须包含config对象，当前scheme: %s", item.getFormItemId(), scheme);
        }
        Map<String, Object> config = (Map<String, Object>) scheme.get("config");
        FormItemTypeEnum type = item.getType();
        switch (type) {
            case RADIO:
            case SELECT:
                if (!config.containsKey("options") || !(config.get("options") instanceof List)) {
                    return String.format("表单项[%s]类型为%s，config中必须包含options数组", item.getFormItemId(), type);
                }
                List<?> opts = (List<?>) config.get("options");
                if (opts.isEmpty()) {
                    return String.format("表单项[%s]类型为%s，options不能为空", item.getFormItemId(), type);
                }
                for (Object opt : opts) {
                    if (!(opt instanceof Map)) {
                        return String.format("表单项[%s]的options格式错误，每个选项必须是{label, value}对象", item.getFormItemId());
                    }
                    Map<String, Object> optMap = (Map<String, Object>) opt;
                    if (!optMap.containsKey("label") || !optMap.containsKey("value")) {
                        return String.format("表单项[%s]的选项缺少label或value字段", item.getFormItemId());
                    }
                }
                break;
            case CHECKBOX:
                if (!config.containsKey("options") || !(config.get("options") instanceof List)) {
                    return String.format("表单项[%s]类型为CHECKBOX，config中必须包含options数组", item.getFormItemId());
                }
                break;
            case IMAGE_SELECT:
                if (!config.containsKey("options") || !(config.get("options") instanceof List)) {
                    return String.format("表单项[%s]类型为IMAGE_SELECT，config中必须包含options数组", item.getFormItemId());
                }
                break;
            case CASCADER:
                if (!config.containsKey("options") || !(config.get("options") instanceof List)) {
                    return String.format("表单项[%s]类型为CASCADER，config中必须包含options数组", item.getFormItemId());
                }
                break;
            case MATRIX_INPUT:
            case MATRIX_SCALE:
            case MATRIX_SELECT:
                if (!scheme.containsKey("table") || !(scheme.get("table") instanceof Map)) {
                    return String.format("表单项[%s]类型为%s，scheme中必须包含table对象(rows, columns)", item.getFormItemId(), type);
                }
                break;
            case SUB_FORM:
                if (!scheme.containsKey("childList") || !(scheme.get("childList") instanceof List)) {
                    return String.format("表单项[%s]类型为SUB_FORM，scheme中必须包含childList数组", item.getFormItemId());
                }
                break;
            case GOODS_SELECT:
                if (!scheme.containsKey("goodsList") || !(scheme.get("goodsList") instanceof List)) {
                    return String.format("表单项[%s]类型为GOODS_SELECT，scheme中必须包含goodsList数组", item.getFormItemId());
                }
                break;
            case RESERVE_DAY:
            case RESERVE_TIME_RANGE:
                if (!scheme.containsKey("reserveProjectList") || !(scheme.get("reserveProjectList") instanceof List)) {
                    return String.format("表单项[%s]类型为%s，scheme中必须包含reserveProjectList数组", item.getFormItemId(), type);
                }
                break;
            default:
                break;
        }
        return null;
    }

    /**
     * 根据表单项类型构建默认 scheme
     */
    public static Map<String, Object> buildDefaultScheme(FormItemTypeEnum type) {
        if (type == null) {
            return buildEmptyScheme();
        }
        switch (type) {
            case RADIO:
            case SELECT:
                return buildOptionScheme();
            case CHECKBOX:
                return buildCheckboxScheme();
            case IMAGE_SELECT:
                return buildImageSelectScheme();
            case CASCADER:
                return buildCascaderScheme();
            case MATRIX_INPUT:
            case MATRIX_SCALE:
            case MATRIX_SELECT:
                return buildMatrixScheme();
            case SUB_FORM:
                return buildSubFormScheme();
            case GOODS_SELECT:
                return buildGoodsScheme();
            case RESERVE_DAY:
                return buildReserveScheme();
            case RESERVE_TIME_RANGE:
                return buildReserveTimeRangeScheme();
            case SORT:
            case HORIZONTAL_INPUT:
                return buildListScheme();
            case RANDOM_NUMBER:
                return buildRandomNumberScheme();
            default:
                return buildEmptyScheme();
        }
    }

    private static Map<String, Object> buildOptionScheme() {
        Map<String, Object> scheme = new HashMap<>();
        Map<String, Object> config = new HashMap<>();
        config.put("optionsType", "0");
        List<Map<String, String>> options = new ArrayList<>();
        options.add(buildOption("选项1", "1"));
        options.add(buildOption("选项2", "2"));
        config.put("options", options);
        scheme.put("config", config);
        return scheme;
    }

    private static Map<String, Object> buildCheckboxScheme() {
        Map<String, Object> scheme = new HashMap<>();
        Map<String, Object> config = new HashMap<>();
        List<Map<String, String>> options = new ArrayList<>();
        options.add(buildOption("选项1", "1"));
        options.add(buildOption("选项2", "2"));
        config.put("options", options);
        config.put("showVoteResult", false);
        scheme.put("config", config);
        return scheme;
    }

    private static Map<String, Object> buildImageSelectScheme() {
        Map<String, Object> scheme = new HashMap<>();
        Map<String, Object> config = new HashMap<>();
        config.put("optionsType", "0");
        config.put("options", new ArrayList<>());
        scheme.put("config", config);
        scheme.put("multiple", false);
        return scheme;
    }

    private static Map<String, Object> buildCascaderScheme() {
        Map<String, Object> scheme = new HashMap<>();
        Map<String, Object> config = new HashMap<>();
        config.put("optionsType", "0");
        config.put("options", new ArrayList<>());
        scheme.put("config", config);
        return scheme;
    }

    private static Map<String, Object> buildMatrixScheme() {
        Map<String, Object> scheme = new HashMap<>();
        Map<String, Object> table = new HashMap<>();
        table.put("rows", new ArrayList<>());
        table.put("columns", new ArrayList<>());
        scheme.put("table", table);
        return scheme;
    }

    private static Map<String, Object> buildSubFormScheme() {
        Map<String, Object> scheme = new HashMap<>();
        scheme.put("childList", new ArrayList<>());
        return scheme;
    }

    private static Map<String, Object> buildGoodsScheme() {
        Map<String, Object> scheme = new HashMap<>();
        scheme.put("goodsList", new ArrayList<>());
        return scheme;
    }

    private static Map<String, Object> buildReserveScheme() {
        Map<String, Object> scheme = new HashMap<>();
        scheme.put("reserveProjectList", new ArrayList<>());
        return scheme;
    }

    private static Map<String, Object> buildReserveTimeRangeScheme() {
        Map<String, Object> scheme = new HashMap<>();
        scheme.put("reserveProjectList", new ArrayList<>());
        return scheme;
    }

    private static Map<String, Object> buildListScheme() {
        Map<String, Object> scheme = new HashMap<>();
        scheme.put("list", new ArrayList<>());
        return scheme;
    }

    private static Map<String, Object> buildRandomNumberScheme() {
        Map<String, Object> scheme = new HashMap<>();
        scheme.put("submitVisible", false);
        scheme.put("rules", new ArrayList<>());
        return scheme;
    }

    private static Map<String, String> buildOption(String label, String value) {
        Map<String, String> option = new HashMap<>();
        option.put("label", label);
        option.put("value", value);
        return option;
    }

    private static Map<String, Object> buildEmptyScheme() {
        Map<String, Object> scheme = new HashMap<>();
        scheme.put("config", new HashMap<>());
        return scheme;
    }
}
