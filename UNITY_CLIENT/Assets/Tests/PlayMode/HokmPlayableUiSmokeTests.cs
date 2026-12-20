using System.Collections;
using NUnit.Framework;
using UnityEngine;
using UnityEngine.TestTools;
using UnityEngine.UI;

public sealed class HokmPlayableUiSmokeTests
{
    [UnityTest]
    public IEnumerator PlayableControllerBuildsMenuCanvasAndStartButtons()
    {
        GameObject root = new GameObject("Playable UI smoke test");
        root.AddComponent<HokmPlayableMatchController>();
        yield return null;

        Assert.IsNotNull(root.GetComponentInChildren<Canvas>(true), "The offline UI should create a Canvas.");
        Button[] buttons = root.GetComponentsInChildren<Button>(true);
        Assert.GreaterOrEqual(buttons.Length, 3, "The main menu should expose 3-hand, 7-hand and return controls.");

        Object.Destroy(root);
        yield return null;
    }
}
