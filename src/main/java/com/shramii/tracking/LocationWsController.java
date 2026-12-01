package com.shramii.tracking;

import com.shramii.security.UserPrincipal;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;

@Slf4j
@Controller
@RequiredArgsConstructor
public class LocationWsController {
    private final TrackingService trackingService;


    @MessageMapping("/location")
    public void location(LocationMessage msg, Principal principal) {
        UserPrincipal agent = (UserPrincipal) ((Authentication) principal).getPrincipal();
        trackingService.record(agent, msg);
    }

    @MessageExceptionHandler
    public void onError(Exception e) {
        log.warn("Rejected location message: {}", e.getMessage());
    }
}
