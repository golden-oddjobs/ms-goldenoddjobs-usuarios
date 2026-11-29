package cl.goldenoddjobs.users.controller;

import cl.goldenoddjobs.users.dto.AssignGroupRequest;
import cl.goldenoddjobs.users.events.EventPublisher;
import cl.goldenoddjobs.users.events.OperationEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;
import software.amazon.awssdk.services.cognitoidentityprovider.model.AdminAddUserToGroupRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class RegistrationControllerTest {

    private CognitoIdentityProviderClient cognito;
    private EventPublisher events;
    private RegistrationController controller;

    @BeforeEach
    void setUp() {
        cognito = mock(CognitoIdentityProviderClient.class);
        events = mock(EventPublisher.class);
        controller = new RegistrationController(cognito, events);
        ReflectionTestUtils.setField(controller, "userPoolId", "us-east-1_test");
    }

    private static AssignGroupRequest request(String email, String role) {
        AssignGroupRequest request = new AssignGroupRequest();
        request.setEmail(email);
        request.setRole(role);
        return request;
    }

    private String assignedGroup() {
        ArgumentCaptor<AdminAddUserToGroupRequest> captor = ArgumentCaptor.forClass(AdminAddUserToGroupRequest.class);
        verify(cognito).adminAddUserToGroup(captor.capture());
        return captor.getValue().groupName();
    }

    @Test
    void developerCanRegisterAsDeveloper() {
        controller.assignGroup(request("dev@example.com", "DESARROLLADOR"));
        assertEquals("DESARROLLADOR", assignedGroup());
    }

    @Test
    void nobodyCanMakeThemselvesAdmin() {
        controller.assignGroup(request("evil@example.com", "ADMIN"));
        assertEquals("SOLICITANTE", assignedGroup());
    }

    @Test
    void registrationIsWrittenToTheAuditLog() {
        controller.assignGroup(request("ana@example.com", "SOLICITANTE"));

        ArgumentCaptor<OperationEvent> captor = ArgumentCaptor.forClass(OperationEvent.class);
        verify(events).publish(captor.capture());
        assertEquals("USER_REGISTERED", captor.getValue().type());
        assertEquals("ana@example.com", captor.getValue().actor().email());
        assertEquals("SOLICITANTE", captor.getValue().actor().role());
    }
}
