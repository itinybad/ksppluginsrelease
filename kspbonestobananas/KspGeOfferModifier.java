package net.runelite.client.plugins.microbot.kspbonestobananas;

import java.awt.Rectangle;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.util.grandexchange.GrandExchangeSlots;
import net.runelite.client.plugins.microbot.util.grandexchange.Rs2GrandExchange;
import net.runelite.client.plugins.microbot.util.keyboard.Rs2Keyboard;
import net.runelite.client.plugins.microbot.util.widget.Rs2Widget;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static net.runelite.client.plugins.microbot.util.Global.sleep;
import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/** Reprices an existing GE slot; never aborts or submits a new offer. */
final class KspGeOfferModifier
{
    private static final Logger log = LoggerFactory.getLogger(KspGeOfferModifier.class);
    private static final int GE_PRICE_X_CHILD = 12;

    private KspGeOfferModifier() { }

    private static boolean geSetupOpen()
    {
        return Rs2Widget.isWidgetVisible(InterfaceID.GeOffers.SETUP);
    }

    private static boolean gePriceInputOpen()
    {
        return Rs2Widget.isWidgetVisible(InterfaceID.Chatbox.MES_TEXT2);
    }

    static boolean modifyPrice(GrandExchangeSlots slot, int price)
    {
        if (slot == null || price <= 0) return false;
        if (!Rs2GrandExchange.isOpen())
        {
            log.warn("GE modify aborted: GE not open | slot={} price={}", slot, price);
            return false;
        }
        if (Rs2GrandExchange.isOfferScreenOpen() || geSetupOpen())
        {
            Rs2GrandExchange.backToOverview();
            if (!sleepUntil(() -> Rs2GrandExchange.isOpen()
                    && !Rs2GrandExchange.isOfferScreenOpen()
                    && !geSetupOpen(), 2500))
            {
                log.warn("GE modify aborted: stuck on offer screen | slot={} price={}", slot, price);
                return false;
            }
        }

        Widget slotWidget = Rs2Widget.getWidget(InterfaceID.GeOffers.INDEX_0 + slot.ordinal());
        if (slotWidget == null)
        {
            log.warn("GE modify aborted: slot widget missing | slot={} price={}", slot, price);
            return false;
        }

        Rs2Widget.clickWidgetFast(slotWidget, 2, 3);
        if (!sleepUntil(() -> geSetupOpen() || Rs2GrandExchange.isOfferScreenOpen(), 3500))
        {
            log.warn("GE modify aborted: slot click did not open offer/setup | slot={} price={}", slot, price);
            return false;
        }
        if (!geSetupOpen())
        {
            if (!Rs2Widget.clickWidget(InterfaceID.GeOffers.DETAILS_MODIFY)
                    || !sleepUntil(KspGeOfferModifier::geSetupOpen, 3000))
            {
                log.warn("GE modify aborted: DETAILS_MODIFY did not open setup | slot={} price={}", slot, price);
                return false;
            }
        }

        Rectangle priceButtonBounds = Microbot.getClientThread().runOnClientThreadOptional(() -> {
            Widget setup = Microbot.getClient().getWidget(InterfaceID.GeOffers.SETUP);
            Widget customPrice = setup == null ? null : setup.getChild(GE_PRICE_X_CHILD);
            if (customPrice == null || customPrice.isHidden()) return null;
            Rectangle bounds = customPrice.getBounds();
            return bounds == null || bounds.isEmpty() ? null : new Rectangle(bounds);
        }).orElse(null);

        if (priceButtonBounds == null)
        {
            log.warn("GE modify aborted: price button unavailable | slot={} price={}", slot, price);
            return false;
        }

        Microbot.getMouse().click(priceButtonBounds);
        if (!sleepUntil(KspGeOfferModifier::gePriceInputOpen, 2500))
        {
            log.warn("GE modify aborted: price chatbox input did not open | slot={} price={}", slot, price);
            return false;
        }

        sleep(300, 500);
        Rs2GrandExchange.setChatboxValue(price);
        sleep(300, 500);
        Rs2Keyboard.enter();

        if (!sleepUntil(() -> !gePriceInputOpen(), 2500) || !geSetupOpen())
        {
            log.warn("GE modify aborted: price entry did not close chatbox | slot={} price={}", slot, price);
            return false;
        }

        if (!Rs2Widget.clickWidget(InterfaceID.GeOffers.SETUP_CONFIRM))
        {
            log.warn("GE modify aborted: could not click SETUP_CONFIRM | slot={} price={}", slot, price);
            return false;
        }

        sleepUntil(() -> !geSetupOpen() || Rs2Widget.hasWidget("Your offer is much"), 3500);
        if (Rs2Widget.hasWidget("Your offer is much"))
        {
            if (!Rs2Widget.clickWidget("Yes") || !sleepUntil(() -> !geSetupOpen(), 3000))
            {
                log.warn("GE modify aborted: warning dialog not confirmed | slot={} price={}", slot, price);
                return false;
            }
        }
        if (geSetupOpen())
        {
            log.warn("GE modify aborted: setup screen still open after confirm | slot={} price={}", slot, price);
            return false;
        }
        return true;
    }
}
