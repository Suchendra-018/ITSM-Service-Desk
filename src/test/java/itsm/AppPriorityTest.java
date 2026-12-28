package itsm;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AppPriorityTest {
  private final App.Api api = new App.Api(null, null, null, null, null, null);

  @Test
  void derivesPriorityFromImpactAndUrgency() {
    assertPriority("High", "High", "Critical");
    assertPriority("High", "Medium", "High");
    assertPriority("High", "Low", "Medium");
    assertPriority("Medium", "High", "High");
    assertPriority("Medium", "Medium", "Medium");
    assertPriority("Medium", "Low", "Low");
    assertPriority("Low", "High", "Medium");
    assertPriority("Low", "Medium", "Low");
    assertPriority("Low", "Low", "Low");
  }

  @Test
  void preservesExplicitPriorityOverrideWhenRiskLevelsChange() {
    App.Ticket ticket = new App.Ticket();
    ticket.priority = "Low";

    api.apply(ticket, request("High", "High", "Medium"), new App.Account());

    assertEquals("Medium", ticket.priority);
  }

  @Test
  void recalculatesPriorityWhenRiskLevelsChangeWithoutOverride() {
    App.Ticket ticket = new App.Ticket();
    ticket.priority = "Low";

    api.apply(ticket, request("High", "High", null), new App.Account());

    assertEquals("Critical", ticket.priority);
  }

  private void assertPriority(String impact, String urgency, String expected) {
    App.Ticket ticket = new App.Ticket();
    api.apply(ticket, request(impact, urgency, null), new App.Account());
    assertEquals(expected, ticket.priority, impact + "/" + urgency);
  }

  private App.Req request(String impact, String urgency, String priority) {
    return new App.Req(null, null, null, null, null, null, priority, null, impact, urgency,
        null, null, null, null, null, null, null);
  }
}
