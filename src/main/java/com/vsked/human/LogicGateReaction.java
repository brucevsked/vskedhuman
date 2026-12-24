package com.vsked.human;

/**
 * 可组合逻辑门的统一反应接口：给定输入浓度，返回输出链浓度。
 */
public interface LogicGateReaction {
    /** 门类型：AND / OR / NOT */
    String type();

    /** 门链序列（编译产物中实际嵌入的 DNA） */
    DnaSequence gate();

    /** 输出链序列 */
    DnaSequence output();

    /** 在给定输入浓度下模拟 durationSec 秒后的输出浓度（nM） */
    double outputAt(double inputANm, double inputBNm, double gateNm, double durationSec);

    /** AND/OR 需两个输入；NOT 仅用第一个输入 */
    default boolean evaluate(double inputANm, double inputBNm, double gateNm, double durationSec) {
        return outputAt(inputANm, inputBNm, gateNm, durationSec) >= gateNm * 0.5;
    }
}
