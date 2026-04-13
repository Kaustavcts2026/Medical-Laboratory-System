package com.medlab.inventory;

import com.medlab.inventory.dto.AdjustInventoryRequest;
import com.medlab.inventory.dto.InventoryItemResponse;
import com.medlab.inventory.entity.InventoryItem;
import com.medlab.inventory.repository.InventoryItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryItemRepository repo;

    public List<InventoryItemResponse> getAllItems() {
        return repo.findAll().stream().map(this::toResponse).toList();
    }

    public InventoryItemResponse adjustStock(AdjustInventoryRequest req) {
        InventoryItem item = repo.findById(req.getItemId())
                .orElseThrow(() -> new RuntimeException("Inventory item not found with id: " + req.getItemId()));

        int newQty = item.getQuantity() + req.getQuantityChange();
        if (newQty < 0) {
            throw new RuntimeException("Insufficient stock. Current quantity: " + item.getQuantity());
        }
        item.setQuantity(newQty);
        return toResponse(repo.save(item));
    }

    private InventoryItemResponse toResponse(InventoryItem i) {
        InventoryItemResponse r = new InventoryItemResponse();
        r.setId(i.getId());
        r.setItemName(i.getItemName());
        r.setQuantity(i.getQuantity());
        r.setUnit(i.getUnit());
        r.setDescription(i.getDescription());
        r.setLowStockThreshold(i.getLowStockThreshold());
        r.setLowStock(i.getQuantity() <= i.getLowStockThreshold());
        return r;
    }
}