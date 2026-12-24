package com.learningenglish.authoring;

import java.util.*;
import com.learningenglish.account.StudyArea;
import com.learningenglish.learning.QuestionType;
import org.springframework.stereotype.Component;
import static com.learningenglish.account.StudyArea.*;
import static com.learningenglish.learning.QuestionType.*;

@Component
public class QuestionTemplates {
    private final List<AuthoringDtos.Template> templates=List.of(
            t("VOCAB_EN_VI",VOCABULARY,SINGLE_CHOICE,"Chọn nghĩa tiếng Việt","Chọn nghĩa đúng của từ.","Tìm từ trong kho, chọn nghĩa và gợi ý ba phương án nhiễu."),
            t("VOCAB_VI_EN",VOCABULARY,SINGLE_CHOICE,"Chọn từ tiếng Anh","Chọn từ tiếng Anh phù hợp.","Chọn nghĩa tiếng Việt làm đề và từ tiếng Anh làm đáp án."),
            t("VOCAB_ASSEMBLY",VOCABULARY,WORD_ASSEMBLY,"Ghép chữ thành từ","Ghép các chữ thành từ đúng.","Chọn từ đích; hệ thống tạo thẻ chữ để xếp."),
            t("VOCAB_CLOZE",VOCABULARY,TEXT_INPUT,"Điền từ theo ngữ cảnh","Điền từ hoặc cụm từ còn thiếu.","Nhập câu có ô trống và các đáp án được chấp nhận."),
            t("VOCAB_DEFINITION",VOCABULARY,SINGLE_CHOICE,"Chọn từ theo định nghĩa","Chọn từ đúng với định nghĩa.","Dùng định nghĩa tiếng Anh làm đề, các từ cùng từ loại làm phương án."),
            t("VOCAB_PARTNER",VOCABULARY,SINGLE_CHOICE,"Chọn từ kết hợp","Chọn từ ghép đúng thành cụm.","Nhập cụm có ô trống, nghĩa của cụm và các từ để chọn."),
            t("GRAMMAR_CHOICE",GRAMMAR,SINGLE_CHOICE,"Chọn đáp án ngữ pháp","Chọn phương án đúng.","Nhập câu, phương án và chọn đáp án đúng."),
            t("GRAMMAR_CLOZE",GRAMMAR,TEXT_INPUT,"Điền từ / viết lại câu","Hoàn thành câu theo yêu cầu.","Hỗ trợ nhiều cách viết đúng được duyệt."),
            t("GRAMMAR_ORDER",GRAMMAR,SENTENCE_ORDER,"Xếp từ thành câu","Xếp các từ thành câu hoàn chỉnh.","Nhập từ theo thứ tự đúng rồi xáo thẻ; có thể duyệt thêm thứ tự hợp lệ."),
            t("GRAMMAR_CORRECTION",GRAMMAR,ERROR_CORRECTION,"Tìm và sửa lỗi","Chọn phần sai và sửa lại.","Chia câu thành phần, chọn phần có lỗi và nhập cách sửa."),
            t("PRONUNCIATION_CHOICE",PRONUNCIATION,SINGLE_CHOICE,"Phân biệt âm / trọng âm","Nghe và chọn âm hoặc trọng âm đúng.","Tải audio và nhập từ hoặc âm tiết để người học chọn."),
            t("PRONUNCIATION_SHADOWING",PRONUNCIATION,SELF_RECORDING,"Shadowing / nhại mẫu","Nghe mẫu, ghi âm và tự so sánh.","Tải audio, chọn giọng và chia đoạn có lời đọc; không tính điểm đúng/sai."),
            t("READING_CHOICE",READING,SINGLE_CHOICE,"Đọc hiểu trắc nghiệm","Đọc đoạn văn và chọn đáp án.","Nhập đoạn đọc, câu hỏi và các lựa chọn."),
            t("READING_EVIDENCE",READING,READING_EVIDENCE,"Đọc và tìm bằng chứng","Chọn đáp án và câu làm bằng chứng.","Chia đoạn thành câu và chọn câu bằng chứng đúng."),
            t("READING_TEXT",READING,TEXT_INPUT,"Đọc và trả lời ngắn","Đọc đoạn văn và trả lời ngắn.","Chỉ chấm theo các đáp án được admin duyệt."),
            t("LISTENING_CHOICE",LISTENING,SINGLE_CHOICE,"Nghe hiểu trắc nghiệm","Nghe và chọn đáp án.","Tải audio và nhập transcript; transcript chỉ mở sau khi người học nộp."),
            t("LISTENING_CLOZE",LISTENING,TEXT_INPUT,"Nghe và điền từ","Nghe và điền từ hoặc cụm từ còn thiếu.","Tải audio, nhập transcript và các đáp án được chấp nhận.")
    );
    /** Only lesson packs create these; the web editor has no form for them. */
    private final List<AuthoringDtos.Template> packOnly=List.of(t("VOCAB_MATCHING",VOCABULARY,MATCHING,"Nối từ với nghĩa","Nối mỗi từ với nghĩa đúng.","Tạo từ gói bài học."));
    public List<AuthoringDtos.Template> all() { return templates; }
    public AuthoringDtos.Template find(String key) { return java.util.stream.Stream.concat(templates.stream(),packOnly.stream()).filter(t->t.key().equals(key)).findFirst().orElseThrow(()->AuthoringProblem.invalid("Unknown question template.")); }
    private static AuthoringDtos.Template t(String key,StudyArea area,QuestionType type,String title,String instruction,String help) { return new AuthoringDtos.Template(key,area,type,title,instruction,help); }
}
