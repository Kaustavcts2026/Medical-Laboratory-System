package com.medlab.order_service.service;

import com.medlab.order_service.dto.CreateOrderRequest;
import com.medlab.order_service.dto.OrderResponse;
import com.medlab.order_service.entity.Order;
import com.medlab.order_service.entity.OrderTest;
import com.medlab.order_service.entity.Sample;
import com.medlab.order_service.enums.OrderStatus;
import com.medlab.order_service.repository.OrderRepository;
import com.medlab.order_service.repository.SampleRepository;
import com.medlab.order_service.enums.OrderPriority;
import org.springframework.stereotype.Service;
import com.medlab.order_service.exception.OrderNotFoundException;

import java.time.LocalDateTime;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final SampleRepository sampleRepository;

    public OrderService(OrderRepository orderRepository,
                        SampleRepository sampleRepository) {
        this.orderRepository = orderRepository;
        this.sampleRepository = sampleRepository;
    }

    // ✅ Create Order
    public OrderResponse createOrder(CreateOrderRequest request) {

        Order order = new Order();
        order.setOrderNumber("ORD-" + System.currentTimeMillis());
        order.setPatientId(request.getPatientId());
        order.setRequestedBy(request.getRequestedBy());
        order.setStatus(OrderStatus.CREATED);
        order.setPriority(
                request.getPriority() != null
                        ? request.getPriority()
                        : OrderPriority.ROUTINE
        );
        order.setCreatedAt(LocalDateTime.now());

        // Add tests
        request.getTests().forEach(testId -> {
            OrderTest ot = new OrderTest();
            ot.setTestId(testId);
            ot.setOrder(order);
            order.getOrderTests().add(ot);
        });

        Order savedOrder = orderRepository.save(order);

        return new OrderResponse(
                savedOrder.getId(),
                savedOrder.getOrderNumber(),
                savedOrder.getStatus().name(),
                savedOrder.getPriority().name()
        );
    }

    // ✅ Get Order
    public Order getOrderById(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
    }

    // ✅ Collect Sample
    public void collectSample(Long orderId, Long collectedBy) {

        Order order = getOrderById(orderId);

        Sample sample = new Sample();
        sample.setOrder(order);
        sample.setCollectedBy(collectedBy);
        sample.setCollectedAt(LocalDateTime.now());

        sampleRepository.save(sample);

        order.setStatus(OrderStatus.SAMPLE_COLLECTED);
        orderRepository.save(order);
    }

    // ✅ Cancel Order
    public void cancelOrder(Long orderId) {

        Order order = getOrderById(orderId);
        order.setStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);
    }
}
