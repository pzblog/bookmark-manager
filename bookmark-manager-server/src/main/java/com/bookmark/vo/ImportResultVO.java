package com.bookmark.vo;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class ImportResultVO {

    /** 本批成功数 */
    private int batchSuccessCount;
    /** 本批失败数 */
    private int batchFailedCount;
    /** 本批跳过重复数 */
    private int batchDuplicateCount;

    /** 累计成功数 */
    private int successCount;
    /** 累计失败数 */
    private int failedCount;
    /** 累计重复（含预览阶段统计 + 确认阶段新发现） */
    private int duplicateCount;
    private int invalidCount;
    private int skippedCount;

    /** 已处理条数（可导入列表进度） */
    private int processedCount;
    /** 可导入总数 */
    private int totalCount;
    /** 是否全部处理完 */
    private boolean finished;

    private List<ImportBatchItemVO> items;
}
