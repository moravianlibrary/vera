package cz.mzk.vera.plugin.deliverychannel;

// PLG-api-kinds: Delivery channel.
public record DeliveryFile(String name, String type, byte[] content) { }
