using System.Collections;
using System.Collections.Generic;
using System.Text;
using HokmIrani.Core;
using UnityEngine;
using UnityEngine.UI;

/// <summary>
/// Runtime, self-contained offline UI for one human and three AI players.
/// Uses Unity UGUI so the scene can be created from the Editor menu without a hand-authored canvas.
/// </summary>
public sealed class HokmPlayableMatchController : MonoBehaviour
{
    [SerializeField, Min(0f)] private float aiTurnDelay = 0.65f;
    private HokmOfflineGameSession session;
    private Canvas canvas;
    private Font uiFont;
    private Text titleText, statusText, scoreText, trickText, playersText;
    private Transform cardContainer;
    private GameObject overlay;
    private bool aiRunning;

    private void Start()
    {
        BuildUi();
        ShowMainMenu();
    }

    private void BuildUi()
    {
        uiFont = Resources.GetBuiltinResource<Font>("Arial.ttf");
        GameObject canvasObject = new GameObject("Hokm Offline UI", typeof(RectTransform), typeof(Canvas), typeof(CanvasScaler), typeof(GraphicRaycaster));
        canvasObject.transform.SetParent(transform, false);
        canvas = canvasObject.GetComponent<Canvas>();
        canvas.renderMode = RenderMode.ScreenSpaceOverlay;
        CanvasScaler scaler = canvasObject.GetComponent<CanvasScaler>();
        scaler.uiScaleMode = CanvasScaler.ScaleMode.ScaleWithScreenSize;
        scaler.referenceResolution = new Vector2(1080, 1920);
        scaler.matchWidthOrHeight = 0.5f;

        overlay = Panel("Main Panel", canvas.transform, new Vector2(0.5f, 0.5f), new Vector2(0.5f, 0.5f), Vector2.zero, new Vector2(1000, 1780), new Color(0.035f, 0.055f, 0.07f, 0.72f));
        titleText = Label("عنوان", overlay.transform, "حکم ایرانی", 48, TextAnchor.MiddleCenter, new Vector2(0, 800), new Vector2(920, 100));
        statusText = Label("وضعیت", overlay.transform, "بازی آفلاین", 32, TextAnchor.MiddleCenter, new Vector2(0, 680), new Vector2(920, 90));
        scoreText = Label("امتیاز", overlay.transform, "", 27, TextAnchor.MiddleCenter, new Vector2(0, 560), new Vector2(920, 70));
        playersText = Label("بازیکنان", overlay.transform, "", 25, TextAnchor.MiddleCenter, new Vector2(0, 440), new Vector2(920, 100));
        trickText = Label("تریک", overlay.transform, "", 34, TextAnchor.MiddleCenter, new Vector2(0, 220), new Vector2(920, 150));

        GameObject cardScroll = new GameObject("دست شما", typeof(RectTransform), typeof(ScrollRect), typeof(Image));
        cardScroll.transform.SetParent(overlay.transform, false);
        RectTransform scrollRect = cardScroll.GetComponent<RectTransform>();
        scrollRect.anchorMin = new Vector2(0.04f, 0.10f);
        scrollRect.anchorMax = new Vector2(0.96f, 0.30f);
        scrollRect.offsetMin = Vector2.zero;
        scrollRect.offsetMax = Vector2.zero;
        cardScroll.GetComponent<Image>().color = new Color(0.12f, 0.15f, 0.16f, 0.95f);

        GameObject viewport = new GameObject("Viewport", typeof(RectTransform), typeof(Image), typeof(Mask));
        viewport.transform.SetParent(cardScroll.transform, false);
        RectTransform viewportRect = viewport.GetComponent<RectTransform>();
        viewportRect.anchorMin = Vector2.zero; viewportRect.anchorMax = Vector2.one;
        viewportRect.offsetMin = new Vector2(8, 8); viewportRect.offsetMax = new Vector2(-8, -8);
        viewport.GetComponent<Image>().color = Color.white;
        viewport.GetComponent<Mask>().showMaskGraphic = false;

        GameObject content = new GameObject("Cards", typeof(RectTransform), typeof(HorizontalLayoutGroup), typeof(ContentSizeFitter));
        content.transform.SetParent(viewport.transform, false);
        RectTransform contentRect = content.GetComponent<RectTransform>();
        contentRect.anchorMin = new Vector2(0, 0); contentRect.anchorMax = new Vector2(0, 1);
        contentRect.pivot = new Vector2(0, 0.5f);
        HorizontalLayoutGroup layout = content.GetComponent<HorizontalLayoutGroup>();
        layout.spacing = 12; layout.padding = new RectOffset(12, 12, 10, 10);
        layout.childAlignment = TextAnchor.MiddleLeft;
        layout.childControlWidth = false; layout.childControlHeight = false;
        layout.childForceExpandWidth = false; layout.childForceExpandHeight = false;
        ContentSizeFitter fitter = content.GetComponent<ContentSizeFitter>();
        fitter.horizontalFit = ContentSizeFitter.FitMode.PreferredSize;
        fitter.verticalFit = ContentSizeFitter.FitMode.Unconstrained;
        cardContainer = content.transform;
        ScrollRect scroll = cardScroll.GetComponent<ScrollRect>();
        scroll.viewport = viewportRect; scroll.content = contentRect; scroll.horizontal = true; scroll.vertical = false;
        scroll.movementType = ScrollRect.MovementType.Clamped;

        Button menuButton = MakeButton("بازگشت به منو", overlay.transform, "منوی اصلی", new Vector2(0, -760), new Vector2(300, 70), ShowMainMenu);
        menuButton.GetComponent<Image>().color = new Color(0.35f, 0.18f, 0.10f);
    }

    private void ShowMainMenu()
    {
        StopAllCoroutines();
        aiRunning = false;
        ClearCards();
        statusText.text = "بازی آفلاین؛ یک نفر در برابر سه هوش مصنوعی";
        scoreText.text = "تعداد دست کامل را انتخاب کنید";
        playersText.text = "شما  |  بازیکن دوم  |  بازیکن سوم  |  بازیکن چهارم";
        trickText.text = "حکم ایرانی";
        RemoveNamedButtons("Start3"); RemoveNamedButtons("Start7");
        MakeButton("Start3", overlay.transform, "شروع مسابقه ۳ دستی", new Vector2(0, 80), new Vector2(600, 100), delegate { StartMatch(3); });
        MakeButton("Start7", overlay.transform, "شروع مسابقه ۷ دستی", new Vector2(0, -50), new Vector2(600, 100), delegate { StartMatch(7); });
    }

    private void StartMatch(int hands)
    {
        RemoveNamedButtons("Start3"); RemoveNamedButtons("Start7");
        session = new HokmOfflineGameSession(hands, 0, 0, (uint)Random.Range(1, int.MaxValue));
        Refresh();
        if (session.Status == HokmOfflineSessionStatus.AwaitingTrumpSelection) ShowTrumpSelection();
        else RunAiIfNeeded();
    }

    private void ShowTrumpSelection()
    {
        RemoveNamedButtons("Trump_");
        statusText.text = "شما حاکم هستید؛ حکم را انتخاب کنید";
        string[] names = { "گشنیز ♣", "خشت ♦", "دل ♥", "پیک ♠" };
        for (int i = 0; i < 4; i++)
        {
            CardSuit suit = (CardSuit)i;
            MakeButton("Trump_" + i, overlay.transform, names[i], new Vector2((i - 1.5f) * 205f, 20), new Vector2(190, 100), delegate
            {
                RemoveNamedButtons("Trump_");
                session.ChooseTrump(suit);
                Refresh();
                RunAiIfNeeded();
            });
        }
    }

    private void PlayCard(string cardId)
    {
        if (session == null || !session.IsHumanTurn || aiRunning) return;
        PlayResult result = session.PlayHumanCard(cardId);
        if (!result.Accepted) { statusText.text = "این کارت مجاز نیست؛ خال را رعایت کنید."; return; }
        Refresh();
        RunAiIfNeeded();
    }

    private void RunAiIfNeeded()
    {
        if (session == null || aiRunning) return;
        if (session.Status == HokmOfflineSessionStatus.HandComplete)
        {
            ShowHandComplete();
            return;
        }
        if (session.Status == HokmOfflineSessionStatus.MatchComplete)
        {
            ShowMatchComplete();
            return;
        }
        if (!session.IsHumanTurn) StartCoroutine(AdvanceAi());
        else Refresh();
    }

    private IEnumerator AdvanceAi()
    {
        aiRunning = true;
        while (session != null && session.Status == HokmOfflineSessionStatus.Playing && !session.IsHumanTurn)
        {
            statusText.text = "نوبت هوش مصنوعی...";
            yield return new WaitForSeconds(aiTurnDelay);
            session.AdvanceAiTurn();
            Refresh();
            if (session.Status != HokmOfflineSessionStatus.Playing) break;
        }
        aiRunning = false;
        if (session == null) yield break;
        if (session.Status == HokmOfflineSessionStatus.HandComplete) ShowHandComplete();
        else if (session.Status == HokmOfflineSessionStatus.MatchComplete) ShowMatchComplete();
        else Refresh();
    }

    private void ShowHandComplete()
    {
        statusText.text = "این دست تمام شد";
        int winner = session.LastCompletedHandWinningTeam;
        trickText.text = winner == 0 ? "تیم شما این دست را برد" : "تیم حریف این دست را برد";
        RemoveNamedButtons("Continue");
        MakeButton("Continue", overlay.transform, "ادامه مسابقه", new Vector2(0, -30), new Vector2(420, 90), delegate
        {
            RemoveNamedButtons("Continue");
            session.ContinueAfterHand();
            Refresh();
            if (session.Status == HokmOfflineSessionStatus.AwaitingTrumpSelection) ShowTrumpSelection();
            else RunAiIfNeeded();
        });
    }

    private void ShowMatchComplete()
    {
        statusText.text = "مسابقه به پایان رسید";
        trickText.text = session.Match.WinningTeam == 0 ? "تبریک! شما برنده شدید" : "تیم حریف برنده شد";
        RemoveNamedButtons("Continue");
        MakeButton("Continue", overlay.transform, "شروع مسابقه جدید", new Vector2(0, -30), new Vector2(420, 90), ShowMainMenu);
    }

    private void Refresh()
    {
        if (session == null) return;
        scoreText.text = "دست: " + session.Match.CompletedHands + "/" + session.Match.TargetHands +
            "   برد دست‌ها: " + session.Match.TeamZeroHandWins + " - " + session.Match.TeamOneHandWins +
            "   تریک: " + session.CurrentHand.TeamZeroTricks + " - " + session.CurrentHand.TeamOneTricks;
        playersText.text = "کارت‌های بازیکنان: " +
            session.CurrentHand.GetHand(0).Count + " | " +
            session.CurrentHand.GetHand(1).Count + " | " +
            session.CurrentHand.GetHand(2).Count + " | " +
            session.CurrentHand.GetHand(3).Count +
            "    نوبت: " + (session.CurrentPlayer + 1) +
            "    حاکم: " + (session.Match.CurrentHakem + 1);
        if (session.Status == HokmOfflineSessionStatus.AwaitingTrumpSelection)
        {
            trickText.text = "دست شما: " + session.GetHumanHand().Count + " کارت؛ حکم را انتخاب کنید";
            RenderCards(false);
            return;
        }
        if (session.Status == HokmOfflineSessionStatus.Playing)
        {
            statusText.text = session.IsHumanTurn ? "نوبت شما؛ یک کارت انتخاب کنید" : "در حال بازی AI";
            trickText.text = BuildTrickText(session.GetCurrentTrick());
            RenderCards(session.IsHumanTurn);
        }
    }

    private string BuildTrickText(IReadOnlyList<TrickPlay> trick)
    {
        if (trick.Count == 0) return "تریک جدید؛ بازیکن آغازگر کارت می‌اندازد";
        StringBuilder builder = new StringBuilder("کارت‌های روی میز: ");
        for (int i = 0; i < trick.Count; i++)
        {
            if (i > 0) builder.Append("   |   ");
            builder.Append("بازیکن ").Append(trick[i].PlayerIndex + 1).Append(": ").Append(CardName(trick[i].Card));
        }
        return builder.ToString();
    }

    private void RenderCards(bool enabled)
    {
        ClearCards();
        IReadOnlyList<HokmCard> cards = session.GetHumanHand();
        IReadOnlyList<int> legal = session.Status == HokmOfflineSessionStatus.Playing
            ? session.CurrentHand.GetLegalCardIndices(0) : new int[0];
        HashSet<int> legalSet = new HashSet<int>(legal);
        for (int i = 0; i < cards.Count; i++)
        {
            HokmCard card = cards[i];
            bool canPlay = enabled && legalSet.Contains(i);
            Button button = MakeButton("Card_" + card.Id, cardContainer, CardName(card), Vector2.zero, new Vector2(116, 150),
                delegate { PlayCard(card.Id); });
            Image image = button.GetComponent<Image>();
            image.color = canPlay ? new Color(0.96f, 0.93f, 0.82f) : new Color(0.45f, 0.46f, 0.45f);
            button.interactable = canPlay;
            Text label = button.GetComponentInChildren<Text>();
            label.color = IsRed(card.Suit) ? new Color(0.70f, 0.05f, 0.07f) : new Color(0.06f, 0.07f, 0.08f);
            label.fontSize = 25;
        }
    }

    private static string CardName(HokmCard card)
    {
        string rank = card.Rank == 14 ? "A" : card.Rank == 13 ? "K" : card.Rank == 12 ? "Q" :
            card.Rank == 11 ? "J" : card.Rank.ToString();
        string suit = card.Suit == CardSuit.Clubs ? "♣" : card.Suit == CardSuit.Diamonds ? "♦" :
            card.Suit == CardSuit.Hearts ? "♥" : "♠";
        return rank + "\n" + suit;
    }

    private static bool IsRed(CardSuit suit) => suit == CardSuit.Hearts || suit == CardSuit.Diamonds;

    private void ClearCards()
    {
        if (cardContainer == null) return;
        for (int i = cardContainer.childCount - 1; i >= 0; i--) Destroy(cardContainer.GetChild(i).gameObject);
    }

    private void RemoveNamedButtons(string prefix)
    {
        if (overlay == null) return;
        Button[] buttons = overlay.GetComponentsInChildren<Button>(true);
        for (int i = buttons.Length - 1; i >= 0; i--)
            if (buttons[i].name.StartsWith(prefix)) Destroy(buttons[i].gameObject);
    }

    private GameObject Panel(string name, Transform parent, Vector2 anchorMin, Vector2 anchorMax,
        Vector2 position, Vector2 size, Color color)
    {
        GameObject go = new GameObject(name, typeof(RectTransform), typeof(Image));
        go.transform.SetParent(parent, false);
        RectTransform rect = go.GetComponent<RectTransform>();
        rect.anchorMin = anchorMin; rect.anchorMax = anchorMax; rect.anchoredPosition = position; rect.sizeDelta = size;
        go.GetComponent<Image>().color = color;
        return go;
    }

    private Text Label(string name, Transform parent, string value, int fontSize, TextAnchor anchor,
        Vector2 position, Vector2 size)
    {
        GameObject go = new GameObject(name, typeof(RectTransform), typeof(Text));
        go.transform.SetParent(parent, false);
        RectTransform rect = go.GetComponent<RectTransform>();
        rect.anchorMin = rect.anchorMax = new Vector2(0.5f, 0.5f); rect.anchoredPosition = position; rect.sizeDelta = size;
        Text text = go.GetComponent<Text>();
        text.font = uiFont; text.text = value; text.fontSize = fontSize; text.alignment = anchor;
        text.color = new Color(0.96f, 0.91f, 0.78f); text.horizontalOverflow = HorizontalWrapMode.Wrap;
        text.verticalOverflow = VerticalWrapMode.Overflow;
        return text;
    }

    private Button MakeButton(string name, Transform parent, string caption, Vector2 position,
        Vector2 size, UnityEngine.Events.UnityAction action)
    {
        GameObject go = new GameObject(name, typeof(RectTransform), typeof(Image), typeof(Button));
        go.transform.SetParent(parent, false);
        RectTransform rect = go.GetComponent<RectTransform>();
        rect.anchorMin = rect.anchorMax = new Vector2(0.5f, 0.5f); rect.anchoredPosition = position; rect.sizeDelta = size;
        Image image = go.GetComponent<Image>(); image.color = new Color(0.82f, 0.72f, 0.53f);
        Button button = go.GetComponent<Button>();
        button.targetGraphic = image;
        button.onClick.AddListener(action);
        Text label = Label("Label", go.transform, caption, 28, TextAnchor.MiddleCenter, Vector2.zero, size - new Vector2(12, 8));
        label.color = new Color(0.08f, 0.07f, 0.05f);
        return button;
    }
}
