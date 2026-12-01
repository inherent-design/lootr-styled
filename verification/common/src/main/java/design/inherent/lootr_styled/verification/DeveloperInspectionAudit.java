package design.inherent.lootr_styled.verification;

import com.google.gson.JsonObject;
import design.inherent.reform.minecraft.client.ClientEditingWorkflow;
import design.inherent.reform.minecraft.client.ClientUiInspectionSnapshot;
import design.inherent.reform.owner.PolicyRefusal;
import java.util.Optional;

/** Counts the actual product capture delegate, without replacing its target or result. */
public final class DeveloperInspectionAudit {
  private static int calls;
  private static String destination;
  private static boolean returned;
  private static ClientUiInspectionSnapshot packet;

  private DeveloperInspectionAudit() {}

  static void begin() {
    calls = 0;
    destination = null;
    returned = false;
    packet = null;
  }

  public static void invoked(ClientEditingWorkflow workflow) {
    calls++;
    destination = workflow.navigation().current().map(Object::toString).orElse("absent");
    returned = false;
    packet = null;
  }

  public static void returned(Optional<ClientUiInspectionSnapshot> result) {
    returned = true;
    packet = result.orElse(null);
  }

  static int calls() {
    return calls;
  }

  static JsonObject report() {
    var result = new JsonObject();
    result.addProperty("calls", calls);
    result.addProperty("destinationAtLastInvocation", destination);
    result.addProperty("returnedNormally", returned);
    result.addProperty("returnedPacket", packet != null);
    if (packet != null) {
      try {
        var metadata = packet.metadata();
        result.addProperty("currentAdmission", "ADMITTED");
        result.addProperty("locallyAttached", metadata.locallyAttached());
        result.addProperty("parts", metadata.parts().size());
        result.addProperty("controls", metadata.controls().size());
        result.addProperty("scopes", metadata.graph().scopes().size());
        result.addProperty("nodes", metadata.graph().nodes().size());
        result.addProperty("dependencies", metadata.graph().dependencies().size());
        result.addProperty("operations", metadata.graph().operations().size());
        result.addProperty("truncated", metadata.truncated() || metadata.graph().truncated());
      } catch (PolicyRefusal refused) {
        result.addProperty("currentAdmission", refused.report().issues().getFirst().code());
      } catch (RuntimeException failed) {
        result.addProperty("admissionErrorType", failed.getClass().getName());
      }
    }
    return result;
  }
}
