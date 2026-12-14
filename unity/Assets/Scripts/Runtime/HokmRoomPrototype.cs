using System.Collections.Generic;
using UnityEngine;
using UnityEngine.Rendering;

namespace HokmIrani.UnityClient
{
    /// <summary>
    /// Procedurally builds a lightweight 3D table-room proof of concept.
    /// Replace generated primitives with authored PBR prefabs as the art pipeline arrives.
    /// </summary>
    public sealed class HokmRoomPrototype : MonoBehaviour
    {
        [Range(0, 9)] public int roomStyle;
        [SerializeField] private bool createDemoCards = true;

        private static readonly Color[] WallTones =
        {
            new Color(.48f,.25f,.16f), new Color(.72f,.59f,.39f),
            new Color(.22f,.30f,.29f), new Color(.53f,.36f,.25f),
            new Color(.34f,.23f,.18f), new Color(.70f,.63f,.49f),
            new Color(.24f,.27f,.34f), new Color(.49f,.31f,.20f),
            new Color(.63f,.48f,.31f), new Color(.31f,.22f,.19f)
        };

        private static readonly Color[] TableTones =
        {
            new Color(.20f,.075f,.035f), new Color(.32f,.15f,.07f),
            new Color(.13f,.10f,.07f), new Color(.27f,.12f,.055f),
            new Color(.18f,.09f,.045f), new Color(.38f,.22f,.11f),
            new Color(.12f,.13f,.15f), new Color(.24f,.12f,.06f),
            new Color(.34f,.19f,.08f), new Color(.16f,.075f,.04f)
        };

        private void Start() => BuildRoom(roomStyle);

        public void BuildRoom(int style)
        {
            roomStyle = Mathf.Clamp(style, 0, 9);
            for (int i = transform.childCount - 1; i >= 0; i--)
                Destroy(transform.GetChild(i).gameObject);

            Color wall = WallTones[roomStyle];
            Color wood = TableTones[roomStyle];
            Material floorMat = MakeMaterial(new Color(.34f,.23f,.16f));
            Material wallMat = MakeMaterial(wall);
            Material woodMat = MakeMaterial(wood);
            Material goldMat = MakeMaterial(new Color(.72f,.49f,.17f), .55f);
            Material clothMat = MakeMaterial(new Color(.55f,.08f,.10f));
            Material cardBack = MakeMaterial(new Color(.07f,.16f,.35f));
            Material cardFace = MakeMaterial(new Color(.92f,.88f,.76f));

            CreatePrimitive(PrimitiveType.Cube, "Floor", new Vector3(0,-.12f,0),
                new Vector3(12,.2f,12), floorMat);
            CreatePrimitive(PrimitiveType.Cube, "Back wall", new Vector3(0,2.1f,5.7f),
                new Vector3(12,4.4f,.25f), wallMat);
            CreatePrimitive(PrimitiveType.Cube, "Left wall", new Vector3(-5.85f,2.1f,0),
                new Vector3(.25f,4.4f,11.5f), wallMat);
            CreatePrimitive(PrimitiveType.Cube, "Right wall", new Vector3(5.85f,2.1f,0),
                new Vector3(.25f,4.4f,11.5f), wallMat);

            // Persian-room architectural trim and a shallow arch-like feature.
            for (int x = -4; x <= 4; x += 2)
                CreatePrimitive(PrimitiveType.Cube, "Wall pilaster",
                    new Vector3(x,1.9f,5.48f), new Vector3(.09f,3.7f,.08f), goldMat);
            CreatePrimitive(PrimitiveType.Cube, "Upper cornice",
                new Vector3(0,3.95f,5.45f), new Vector3(11.5f,.14f,.18f), goldMat);
            CreatePrimitive(PrimitiveType.Cube, "Lower dado",
                new Vector3(0,.65f,5.45f), new Vector3(11.5f,.12f,.18f), goldMat);

            // Central low table, legs and decorative rim.
            CreatePrimitive(PrimitiveType.Cylinder, "Table top", new Vector3(0,.82f,0),
                new Vector3(3.9f,.22f,2.65f), woodMat);
            CreatePrimitive(PrimitiveType.Cylinder, "Table inset", new Vector3(0,.945f,0),
                new Vector3(3.55f,.035f,2.30f), goldMat);
            CreatePrimitive(PrimitiveType.Cylinder, "Playing surface", new Vector3(0,.97f,0),
                new Vector3(3.38f,.025f,2.13f), clothMat);
            for (int x = -1; x <= 1; x += 2)
            for (int z = -1; z <= 1; z += 2)
                CreatePrimitive(PrimitiveType.Cylinder, "Table leg",
                    new Vector3(x*1.35f,.38f,z*.82f), new Vector3(.18f,.85f,.18f), woodMat);

            // Four distinct seating positions around the table.
            Seat(new Vector3(0,.35f,-2.05f), 0, woodMat, clothMat);
            Seat(new Vector3(0,.35f, 2.05f), 180, woodMat, clothMat);
            Seat(new Vector3(-2.75f,.35f,0), 90, woodMat, clothMat);
            Seat(new Vector3(2.75f,.35f,0), -90, woodMat, clothMat);

            if (createDemoCards)
            {
                for (int i = 0; i < 13; i++)
                {
                    float x = (i - 6) * .19f;
                    var card = CreatePrimitive(PrimitiveType.Cube, "Demo card " + (i+1),
                        new Vector3(x,.995f,-.05f), new Vector3(.17f,.035f,.25f), cardFace);
                    card.transform.localRotation = Quaternion.Euler(0, (i-6)*1.5f, 0);
                    CreatePrimitive(PrimitiveType.Cube, "Card back detail",
                        new Vector3(x,1.016f,-.05f), new Vector3(.145f,.008f,.225f), cardBack);
                }
            }

            // Warm ambient light plus a soft overhead key.
            RenderSettings.ambientMode = AmbientMode.Flat;
            RenderSettings.ambientLight = new Color(.48f,.43f,.36f);
            var lightObject = new GameObject("Room key light");
            lightObject.transform.SetParent(transform, false);
            lightObject.transform.position = new Vector3(-2.5f,5f,-2f);
            var light = lightObject.AddComponent<Light>();
            light.type = LightType.Directional;
            light.intensity = 1.15f;
            light.color = new Color(1f,.86f,.69f);
            lightObject.transform.rotation = Quaternion.Euler(48f,-25f,0);

            var cameraObject = Camera.main != null ? Camera.main.gameObject : new GameObject("Main Camera");
            cameraObject.tag = "MainCamera";
            cameraObject.transform.position = new Vector3(0,5.2f,-7.3f);
            cameraObject.transform.rotation = Quaternion.Euler(32f,0,0);
            var camera = cameraObject.GetComponent<Camera>() ?? cameraObject.AddComponent<Camera>();
            camera.fieldOfView = 52f;
            camera.nearClipPlane = .1f;
            camera.farClipPlane = 100f;
            camera.clearFlags = CameraClearFlags.SolidColor;
            camera.backgroundColor = new Color(.09f,.07f,.055f);
        }

        private void Seat(Vector3 position, float yaw, Material wood, Material fabric)
        {
            var root = new GameObject("Player seat");
            root.transform.SetParent(transform, false);
            root.transform.position = position;
            root.transform.rotation = Quaternion.Euler(0,yaw,0);
            MakeChild(PrimitiveType.Cube, "Seat base", root.transform,
                new Vector3(0,.18f,0), new Vector3(1.05f,.28f,.8f), wood);
            MakeChild(PrimitiveType.Cube, "Seat cushion", root.transform,
                new Vector3(0,.34f,0), new Vector3(.92f,.12f,.68f), fabric);
            MakeChild(PrimitiveType.Cube, "Seat back", root.transform,
                new Vector3(0,.72f,.34f), new Vector3(1.05f,.78f,.15f), wood);
        }

        private GameObject MakeChild(PrimitiveType type, string label, Transform parent,
            Vector3 position, Vector3 scale, Material material)
        {
            var go = GameObject.CreatePrimitive(type);
            go.name = label;
            go.transform.SetParent(parent, false);
            go.transform.localPosition = position;
            go.transform.localScale = scale;
            go.GetComponent<Renderer>().sharedMaterial = material;
            var collider = go.GetComponent<Collider>();
            if (collider != null) Destroy(collider);
            return go;
        }

        private GameObject CreatePrimitive(PrimitiveType type, string label,
            Vector3 position, Vector3 scale, Material material)
        {
            var go = MakeChild(type,label,transform,position,scale,material);
            return go;
        }

        private static Material MakeMaterial(Color color, float metallic = 0f)
        {
            Shader shader = Shader.Find("Universal Render Pipeline/Lit") ??
                            Shader.Find("Standard");
            var material = new Material(shader);
            material.color = color;
            if (material.HasProperty("_Metallic")) material.SetFloat("_Metallic", metallic);
            if (material.HasProperty("_Smoothness")) material.SetFloat("_Smoothness", .28f);
            return material;
        }
    }
}
