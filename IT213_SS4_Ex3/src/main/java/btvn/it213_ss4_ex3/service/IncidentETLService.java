package btvn.it213_ss4_ex3.service;


import btvn.it213_ss4_ex3.model.IncidentExtraction;
import btvn.it213_ss4_ex3.model.IncidentReport;
import btvn.it213_ss4_ex3.repository.IncidentRepository;
import btvn.it213_ss4_ex3.repository.IncidentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.converter.BeanOutputConverter;
import java.util.List;

@Service
public class IncidentETLService {

    private static final Logger log = LoggerFactory.getLogger(IncidentETLService.class);

    // Danh sách các mức độ khẩn cấp hợp lệ
    private static final List<String> VALID_URGENCIES = List.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
    // Regex định dạng biển số xe VN (Ví dụ: 29A-12345)
    private static final String LICENSE_PLATE_REGEX = "^[0-9]{2}[A-ZĐ]-[0-9]{4,5}$";

    private final ChatModel chatModel;
    private final IncidentRepository repository;

    // Sử dụng Constructor Injection thay cho @Autowired field (Best Practice)
    public IncidentETLService(ChatModel chatModel, IncidentRepository repository) {
        this.chatModel = chatModel;
        this.repository = repository;
    }

    /**
     * @Transactional đảm bảo nếu có bất kỳ Exception nào (như lỗi parse JSON, lỗi Validation, lỗi DB),
     * toàn bộ quá trình sẽ bị Rollback, không lưu dữ liệu rác vào CSDL.
     */
    @Transactional(rollbackFor = Exception.class)
    public IncidentReport processReport(String rawMessage) {
        log.info("Bắt đầu tiến trình ETL cho tin nhắn sự cố: '{}'", rawMessage);

        try {
            BeanOutputConverter<IncidentExtraction> converter = new BeanOutputConverter<>(IncidentExtraction.class);
            String formatInstructions = converter.getFormatInstructions();

            Prompt prompt = new Prompt("Phân tích tin nhắn sự cố sau: " + rawMessage + "\n" + formatInstructions);

            log.debug("Đang gọi AI Model để bóc tách...");
            String rawResponse = chatModel.call(prompt).getResult().getOutput().getContent();
            log.debug("Phản hồi thô từ AI: \n{}", rawResponse);

            // 1. Làm sạch chuỗi phản hồi (Loại bỏ Markdown block)
            String cleanedJson = cleanJsonResponse(rawResponse);

            // 2. Chuyển đổi JSON sang DTO
            IncidentExtraction dto = converter.convert(cleanedJson);

            // 3. Defensive Validation (Kiểm chứng phòng thủ)
            validateExtraction(dto);

            // 4. Ánh xạ sang Entity
            IncidentReport entity = new IncidentReport();
            entity.setOrderCode(dto.orderCode());
            entity.setLicensePlate(dto.licensePlate());
            entity.setIncidentType(dto.incidentType());
            entity.setUrgency(dto.urgency().toUpperCase());

            // 5. Lưu xuống DB
            IncidentReport savedEntity = repository.save(entity);
            log.info("ETL thành công! Đã lưu sự cố với mã đơn hàng: {}", savedEntity.getOrderCode());

            return savedEntity;

        } catch (Exception e) {
            // Ghi log lỗi đầy đủ kèm context và stacktrace
            log.error("Tiến trình ETL thất bại. Giao dịch bị Rollback. Nguyên nhân: {}", e.getMessage(), e);
            throw new RuntimeException("Lỗi xử lý ETL báo cáo sự cố: " + e.getMessage(), e);
        }
    }

    /**
     * Helper làm sạch chuỗi JSON.
     * Cắt bỏ các tag markdown ```json và ``` thường bị AI sinh thừa.
     */
    private String cleanJsonResponse(String response) {
        if (!StringUtils.hasText(response)) {
            throw new IllegalArgumentException("Phản hồi từ AI bị rỗng.");
        }
        // Dùng Regex xóa tag đầu và cuối
        return response.replaceAll("(?s)^```json\\s*", "")
                .replaceAll("(?s)```\\s*$", "")
                .trim();
    }

    /**
     * Helper kiểm tra tính hợp lệ của dữ liệu (Defensive Validation).
     */
    private void validateExtraction(IncidentExtraction dto) {
        if (dto == null) {
            throw new IllegalArgumentException("Đối tượng DTO bóc tách bị null.");
        }
        if (!StringUtils.hasText(dto.orderCode())) {
            throw new IllegalArgumentException("Dữ liệu không hợp lệ: Trường 'orderCode' không được để trống.");
        }
        if (dto.licensePlate() == null || !dto.licensePlate().matches(LICENSE_PLATE_REGEX)) {
            throw new IllegalArgumentException("Dữ liệu không hợp lệ: 'licensePlate' sai định dạng. Yêu cầu VD: 29A-12345. Thực tế: " + dto.licensePlate());
        }
        if (dto.urgency() == null || !VALID_URGENCIES.contains(dto.urgency().toUpperCase())) {
            throw new IllegalArgumentException("Dữ liệu không hợp lệ: 'urgency' phải thuộc " + VALID_URGENCIES + ". Thực tế: " + dto.urgency());
        }
    }
}