package com.bookmark.dto.request;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;

@Data
public class ImportConfirmRequest {

    @NotBlank(message = "导入凭证不能为空")
    private String importToken;

    /**
     * 本批最多处理条数，默认 30，最大 50。
     * 前端循环调用直到 finished=true。
     */
    @Min(value = 1, message = "batchSize 至少为 1")
    @Max(value = 50, message = "batchSize 不能超过 50")
    private Integer batchSize;
}
