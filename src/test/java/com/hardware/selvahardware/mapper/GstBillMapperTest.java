package com.hardware.selvahardware.mapper;

import com.hardware.selvahardware.dto.gstbill.GstBillItemRequest;
import com.hardware.selvahardware.dto.gstbill.GstBillRequest;
import com.hardware.selvahardware.entity.GstBill;
import com.hardware.selvahardware.entity.GstBillItem;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class GstBillMapperTest {

    @Test
    void updateEntityKeepsExistingItemsCollectionAndReplacesItsContents() {
        GstBillMapper mapper = new GstBillMapper();
        GstBill existing = new GstBill();
        List<GstBillItem> existingItems = new ArrayList<>();
        existingItems.add(new GstBillItem());
        existing.setItems(existingItems);

        GstBillItemRequest updatedItem = GstBillItemRequest.builder()
                .itemNumber(1)
                .particulars("Updated item")
                .hsnCode("1234")
                .quantity(BigDecimal.ONE)
                .rate(BigDecimal.TEN)
                .total(BigDecimal.TEN)
                .build();
        GstBillRequest request = GstBillRequest.builder()
                .items(List.of(updatedItem))
                .build();

        mapper.updateEntity(existing, request);

        assertSame(existingItems, existing.getItems());
        assertEquals(1, existing.getItems().size());
        assertEquals("Updated item", existing.getItems().get(0).getParticulars());
        assertSame(existing, existing.getItems().get(0).getGstBill());
    }
}
