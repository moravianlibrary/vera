package cz.mzk.vera.plugin.deliverychannel;

import java.util.List;

// PLG-api-kinds: Delivery channel.
public record SendInput(String recipient, Object payload, List<DeliveryFile> files) {
    public SendInput(String recipient, Object payload) { this(recipient, payload, List.of()); }
}
