package pl.vistula.booking.equipment;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.vistula.booking.error.ConflictException;
import pl.vistula.booking.error.ResourceNotFoundException;

@RestController
@RequestMapping("/api/equipment")
public class EquipmentController {

    private final EquipmentRepository equipmentRepository;

    public EquipmentController(EquipmentRepository equipmentRepository) {
        this.equipmentRepository = equipmentRepository;
    }

    @GetMapping
    public List<Equipment> list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false, defaultValue = "false") boolean availableOnly) {
        String cleanCategory = category == null ? "" : category.trim();
        return equipmentRepository.search(cleanCategory, availableOnly);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    public Equipment create(@Valid @RequestBody EquipmentRequest request) {
        String tag = request.assetTag().trim().toUpperCase();
        if (equipmentRepository.existsByAssetTagIgnoreCase(tag)) {
            throw new ConflictException("Asset tag already exists: " + tag);
        }
        return equipmentRepository.save(new Equipment(
                tag,
                request.name().trim(),
                request.category().trim(),
                request.quantityTotal(),
                request.available() == null || request.available()
        ));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    public Equipment update(@PathVariable Long id, @Valid @RequestBody EquipmentRequest request) {
        Equipment item = equipmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Equipment not found: id=" + id));
        String tag = request.assetTag().trim().toUpperCase();
        if (equipmentRepository.existsByAssetTagIgnoreCaseAndIdNot(tag, id)) {
            throw new ConflictException("Asset tag already exists: " + tag);
        }
        item.setAssetTag(tag);
        item.setName(request.name().trim());
        item.setCategory(request.category().trim());
        item.setQuantityTotal(request.quantityTotal());
        if (request.available() != null) {
            item.setAvailable(request.available());
        }
        return equipmentRepository.save(item);
    }

    public record EquipmentRequest(
            @NotBlank @Size(max = 40) String assetTag,
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Size(max = 60) String category,
            @NotNull @Min(0) Integer quantityTotal,
            Boolean available
    ) {
    }
}
